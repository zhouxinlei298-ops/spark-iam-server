package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.job;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.properties.IamObservabilityRetentionProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * <p>
 * IAM 可观测性事件留存任务
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-04 09:45:00
 */
@Slf4j
@Component
public class IamObservabilityRetentionJob {

    private final IamObservabilityRetentionStore store;
    private final IamObservabilityRetentionLease lease;
    private final IamObservabilityRetentionProperties properties;
    private final Clock clock;
    private final Counter deletedCounter;
    private final Counter failedCounter;
    private final Counter batchLimitReachedCounter;

    /**
     * 创建留存任务。
     *
     * @param store         事件留存存储
     * @param lease         多实例租约
     * @param properties    留存配置
     * @param clock         留存任务时钟
     * @param meterRegistry 指标注册器
     */
    public IamObservabilityRetentionJob(IamObservabilityRetentionStore store,
                                        IamObservabilityRetentionLease lease,
                                        IamObservabilityRetentionProperties properties,
                                        @Qualifier("iamObservabilityRetentionClock") Clock clock,
                                        MeterRegistry meterRegistry) {
        this.store = store;
        this.lease = lease;
        this.properties = properties;
        this.clock = clock;
        this.deletedCounter = Counter.builder("apollo.iam_observability.retention_deleted").register(meterRegistry);
        this.failedCounter = Counter.builder("apollo.iam_observability.retention_failed").register(meterRegistry);
        this.batchLimitReachedCounter = Counter.builder("apollo.iam_observability.retention_batch_limit_reached")
                .register(meterRegistry);
    }

    /**
     * 清理严格早于留存窗口的事件。
     */
    @Scheduled(cron = "${apollo.iam-observability.retention.cron:0 30 3 * * ?}")
    public void purgeExpiredEvents() {
        if (!properties.isEnabled()) {
            return;
        }
        String invalidConfiguration = invalidConfigurationReason();
        if (invalidConfiguration != null) {
            log.error("IAM observability retention is enabled with invalid configuration: {}", invalidConfiguration);
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (!lease.tryAcquire(properties.getInstanceId(), now, now.plusSeconds(properties.getLeaseSeconds()))) {
            return;
        }
        try {
            purgeBatches(now.minusDays(properties.getDays()));
        } catch (RuntimeException exception) {
            failedCounter.increment();
            log.warn("IAM observability retention failed", exception);
        } finally {
            try {
                lease.release(properties.getInstanceId(), now);
            } catch (RuntimeException exception) {
                failedCounter.increment();
                log.warn("IAM observability retention lease release failed", exception);
            }
        }
    }

    /**
     * 校验留存配置的上下界。
     *
     * <p>批大小上界约束单批 {@code IN (?,?,...)} 的占位符数量，批次数上界约束单次运行的删除总量；
     * 配置越界时任务 fail closed，既不抢占租约也不执行删除。</p>
     *
     * @return 配置合法时返回 {@code null}，否则返回具体越界原因
     */
    private String invalidConfigurationReason() {
        if (properties.getDays() < 1 || properties.getDays() > IamObservabilityRetentionProperties.MAX_DAYS) {
            return "days must be between 1 and " + IamObservabilityRetentionProperties.MAX_DAYS
                    + " but was " + properties.getDays();
        }
        if (properties.getBatchSize() < 1
                || properties.getBatchSize() > IamObservabilityRetentionProperties.MAX_BATCH_SIZE) {
            return "batchSize must be between 1 and " + IamObservabilityRetentionProperties.MAX_BATCH_SIZE
                    + " but was " + properties.getBatchSize();
        }
        if (properties.getMaxBatchesPerRun() < 1
                || properties.getMaxBatchesPerRun() > IamObservabilityRetentionProperties.MAX_BATCHES_PER_RUN) {
            return "maxBatchesPerRun must be between 1 and "
                    + IamObservabilityRetentionProperties.MAX_BATCHES_PER_RUN
                    + " but was " + properties.getMaxBatchesPerRun();
        }
        if (properties.getLeaseSeconds() < 1
                || properties.getLeaseSeconds() > IamObservabilityRetentionProperties.MAX_LEASE_SECONDS) {
            return "leaseSeconds must be between 1 and "
                    + IamObservabilityRetentionProperties.MAX_LEASE_SECONDS
                    + " but was " + properties.getLeaseSeconds();
        }
        if (properties.getInstanceId() == null || properties.getInstanceId().trim().isEmpty()) {
            return "instanceId must not be blank";
        }
        return null;
    }

    private void purgeBatches(LocalDateTime cutoff) {
        boolean batchLimitReached = true;
        for (int batch = 0; batch < properties.getMaxBatchesPerRun(); batch++) {
            int deleted = store.deleteOccurredBefore(cutoff, properties.getBatchSize());
            if (deleted > 0) {
                deletedCounter.increment(deleted);
            }
            if (deleted < properties.getBatchSize()) {
                batchLimitReached = false;
                break;
            }
        }
        if (batchLimitReached) {
            batchLimitReachedCounter.increment();
            log.warn("IAM observability retention reached the configured batch limit");
        }
    }
}
