package org.apollo.oauth.iam.telemetry.infrastructure.catalog;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.iam.telemetry.application.model.SecurityAuditOutboxStatus;
import org.apollo.oauth.iam.telemetry.application.service.SecurityAuditOutboxDeliveryService;
import org.apollo.oauth.iam.telemetry.domain.repository.SecurityAuditOutboxRepository;
import org.apollo.oauth.iam.telemetry.infrastructure.config.SecurityAuditProperties;
import org.apollo.oauth.iam.telemetry.infrastructure.entity.SecurityAuditOutbox;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 安全审计 Outbox 批量投递器。
 * </p>
 *
 * <p>认领更新以状态和时间条件保护，允许多节点并发轮询；超过认领超时时间的
 * PROCESSING 记录会重新认领，避免进程终止后永久积压。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam.security-audit", name = "enabled", havingValue = "true")
public class SecurityAuditOutboxPoller {

    private static final String METRIC_PREFIX = "apollo.iam_security_audit.outbox.";

    private final SecurityAuditOutboxRepository outboxRepository;
    private final SecurityAuditOutboxDeliveryService deliveryService;
    private final SecurityAuditProperties properties;
    private final boolean metricsEnabled;
    private final Counter deliveredCounter;
    private final Counter deliveryFailedCounter;
    private final Counter deadLetteredCounter;
    private final Counter metricsRefreshFailedCounter;
    private final AtomicLong pendingCount = new AtomicLong();
    private final AtomicLong retryCount = new AtomicLong();
    private final AtomicLong processingCount = new AtomicLong();
    private final AtomicLong deadLetterCount = new AtomicLong();

    /**
     * SecurityAuditOutboxPoller构造器。
     *
     * @param outboxRepository      发件箱Repository参数
     * @param deliveryService       delivery服务参数
     * @param properties            properties参数
     * @param meterRegistryProvider meter注册表提供方参数
     */
    public SecurityAuditOutboxPoller(SecurityAuditOutboxRepository outboxRepository,
                                     SecurityAuditOutboxDeliveryService deliveryService,
                                     SecurityAuditProperties properties,
                                     ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.outboxRepository = outboxRepository;
        this.deliveryService = deliveryService;
        this.properties = properties;
        MeterRegistry meterRegistry = meterRegistryProvider == null ? null : meterRegistryProvider.getIfAvailable();
        this.metricsEnabled = meterRegistry != null;
        if (meterRegistry == null) {
            this.deliveredCounter = null;
            this.deliveryFailedCounter = null;
            this.deadLetteredCounter = null;
            this.metricsRefreshFailedCounter = null;
            return;
        }
        this.deliveredCounter = Counter.builder(METRIC_PREFIX + "delivered")
                .description("Security audit outbox events delivered").register(meterRegistry);
        this.deliveryFailedCounter = Counter.builder(METRIC_PREFIX + "delivery_failed")
                .description("Security audit outbox delivery attempts failed").register(meterRegistry);
        this.deadLetteredCounter = Counter.builder(METRIC_PREFIX + "dead_lettered")
                .description("Security audit outbox events moved to dead letter").register(meterRegistry);
        this.metricsRefreshFailedCounter = Counter.builder(METRIC_PREFIX + "metrics_refresh_failed")
                .description("Security audit outbox metrics refresh failures").register(meterRegistry);
        Gauge.builder(METRIC_PREFIX + "pending", this.pendingCount, AtomicLong::doubleValue)
                .description("Security audit outbox events waiting for the first attempt").register(meterRegistry);
        Gauge.builder(METRIC_PREFIX + "retry", this.retryCount, AtomicLong::doubleValue)
                .description("Security audit outbox events waiting for retry").register(meterRegistry);
        Gauge.builder(METRIC_PREFIX + "processing", this.processingCount, AtomicLong::doubleValue)
                .description("Security audit outbox events currently claimed").register(meterRegistry);
        Gauge.builder(METRIC_PREFIX + "dead_letter", this.deadLetterCount, AtomicLong::doubleValue)
                .description("Security audit outbox events requiring manual recovery").register(meterRegistry);
    }

    /**
     * 轮询并投递到本地审计存储。
     */
    @Scheduled(fixedDelayString = "${spark-iam.security-audit.poll-delay-millis:5000}", initialDelay = 10000)
    public void pollPendingEvents() {
        LocalDateTime now = LocalDateTime.now();
        if (metricsEnabled) {
            refreshBacklogGauges();
        }
        List<SecurityAuditOutbox> candidates = pendingOrRetry(now);
        candidates.addAll(staleClaims(now, remaining(candidates)));
        for (SecurityAuditOutbox candidate : candidates) {
            if (!claim(candidate, now)) {
                continue;
            }
            try {
                deliveryService.deliver(candidate);
                increment(deliveredCounter);
            } catch (RuntimeException exception) {
                recordFailure(candidate, exception, now);
                increment(deliveryFailedCounter);
            }
        }
    }

    private void refreshBacklogGauges() {
        try {
            pendingCount.set(countByStatus(SecurityAuditOutboxStatus.PENDING));
            retryCount.set(countByStatus(SecurityAuditOutboxStatus.RETRY));
            processingCount.set(countByStatus(SecurityAuditOutboxStatus.PROCESSING));
            deadLetterCount.set(countByStatus(SecurityAuditOutboxStatus.DEAD_LETTER));
        } catch (RuntimeException exception) {
            increment(metricsRefreshFailedCounter);
        }
    }

    private long countByStatus(SecurityAuditOutboxStatus status) {
        return outboxRepository.count(new QueryWrapper<SecurityAuditOutbox>().eq("status", status.name()));
    }

    private List<SecurityAuditOutbox> pendingOrRetry(LocalDateTime now) {
        return new ArrayList<>(outboxRepository.list(new QueryWrapper<SecurityAuditOutbox>()
                .in("status", Arrays.asList(
                        SecurityAuditOutboxStatus.PENDING.name(), SecurityAuditOutboxStatus.RETRY.name()))
                .le("next_attempt_at", now)
                .orderByAsc("created_at")
                .last("LIMIT " + batchSize())));
    }

    private List<SecurityAuditOutbox> staleClaims(LocalDateTime now, int limit) {
        if (limit <= 0) {
            return new ArrayList<>();
        }
        return new ArrayList<>(outboxRepository.list(new QueryWrapper<SecurityAuditOutbox>()
                .eq("status", SecurityAuditOutboxStatus.PROCESSING.name())
                .lt("claimed_at", now.minusSeconds(claimTimeoutSeconds()))
                .orderByAsc("claimed_at")
                .last("LIMIT " + limit)));
    }

    private boolean claim(SecurityAuditOutbox candidate, LocalDateTime now) {
        if (candidate == null || candidate.getId() == null) {
            return false;
        }
        UpdateWrapper<SecurityAuditOutbox> update = new UpdateWrapper<SecurityAuditOutbox>()
                .eq("id", candidate.getId())
                .set("status", SecurityAuditOutboxStatus.PROCESSING.name())
                .set("claimed_at", now);
        if (SecurityAuditOutboxStatus.PROCESSING.name().equals(candidate.getStatus())) {
            update.eq("status", SecurityAuditOutboxStatus.PROCESSING.name())
                    .lt("claimed_at", now.minusSeconds(claimTimeoutSeconds()));
        } else {
            update.in("status", Arrays.asList(
                            SecurityAuditOutboxStatus.PENDING.name(), SecurityAuditOutboxStatus.RETRY.name()))
                    .le("next_attempt_at", now);
        }
        boolean claimed = outboxRepository.update(update);
        if (claimed) {
            candidate.setStatus(SecurityAuditOutboxStatus.PROCESSING.name()).setClaimedAt(now);
        }
        return claimed;
    }

    private void recordFailure(SecurityAuditOutbox candidate, RuntimeException exception, LocalDateTime now) {
        int attempts = (candidate.getRetryCount() == null ? 0 : candidate.getRetryCount()) + 1;
        boolean deadLetter = attempts >= maxRetryAttempts();
        UpdateWrapper<SecurityAuditOutbox> update = new UpdateWrapper<SecurityAuditOutbox>()
                .eq("id", candidate.getId())
                .eq("status", SecurityAuditOutboxStatus.PROCESSING.name())
                .eq("claimed_at", candidate.getClaimedAt())
                .set("retry_count", attempts)
                .set("last_error_code", errorCode(exception));
        if (deadLetter) {
            update.set("status", SecurityAuditOutboxStatus.DEAD_LETTER.name())
                    .set("dead_lettered_at", now);
            increment(deadLetteredCounter);
            log.error("Security audit outbox moved to dead letter: eventId={}, attempts={}",
                    candidate.getEventId(), attempts, exception);
        } else {
            update.set("status", SecurityAuditOutboxStatus.RETRY.name())
                    .set("next_attempt_at", now.plusSeconds(backoffSeconds(attempts)));
            log.warn("Security audit outbox delivery failed: eventId={}, attempts={}",
                    candidate.getEventId(), attempts, exception);
        }
        if (!outboxRepository.update(update)) {
            throw new IllegalStateException("security audit outbox failure state update failed");
        }
    }

    private int remaining(List<SecurityAuditOutbox> candidates) {
        return Math.max(0, batchSize() - candidates.size());
    }

    private int batchSize() {
        return Math.max(1, properties.getPollBatchSize());
    }

    private int maxRetryAttempts() {
        return Math.max(1, properties.getMaxRetryAttempts());
    }

    private long claimTimeoutSeconds() {
        return Math.max(1L, properties.getClaimTimeoutSeconds());
    }

    private long backoffSeconds(int attempts) {
        long multiplier = 1L << Math.min(6, Math.max(0, attempts - 1));
        return Math.max(1L, properties.getRetryDelaySeconds()) * multiplier;
    }

    private static String errorCode(RuntimeException exception) {
        String name = exception.getClass().getSimpleName();
        return name == null || name.trim().isEmpty() ? "delivery_failure" : name;
    }

    private static void increment(Counter counter) {
        if (counter != null) {
            counter.increment();
        }
    }
}
