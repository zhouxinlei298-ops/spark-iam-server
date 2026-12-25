package com.github.sparkzxl.oauth.administration.oauth.infrastructure.job;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.stereotype.Component;
import com.github.sparkzxl.oauth.administration.oauth.application.port.ClientSecretLifetimePolicyPort;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ClientSecretExpiryNoticeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ClientSecretExpiryReminderProperties;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ClientSecretExpiryNotice;

/**
 * <p>
 * 客户端密钥到期提醒任务（0014 到期治理）。
 * </p>
 *
 * <p>每日按配置 cron 扫描 {@code ACTIVE} 密钥（不扫 RETIRING——轮换中的旧密钥已在退场，
 * 见 0014 裁决 Q8），有效到期 = {@code min(expires_at, issued_at + maxLifetime)}（
 * {@code expires_at} 为 NULL 的存量行按 {@code issued_at + maxLifetime}）。当
 * {@code 0 < 有效到期 - now <= 阈值} 时，同一密钥一次扫描只发「满足条件的最小未提醒阈值」
 * （例如首次运行已剩 5 天只发 T-7，不补发 T-30；阈值含边界）。已到期的 ACTIVE 行不做「即将
 * 到期」提醒，改为每日汇总告警（裁决 Q4：不自动改状态、不自动删除）。</p>
 *
 * <p>幂等与多实例：台账表唯一键 (secret_id, threshold_days, expiry_snapshot) 兜底占位，
 * 已 SENT 的组合不重发；发送失败 attempt_count 加一留待下一轮，达到上限不再自动重试；
 * 任务入口经 lease 保证多实例只有一个实例发送。发送失败/异常只记台账与告警计数，
 * 不抛出；占位→发送→收尾非原子（无事务包裹），进程在「发送成功、收尾前」中断会留下
 * PENDING 并于下一轮重发，属 at-least-once 取舍——告警场景漏发比重复更糟，且重发受
 * 唯一键与尝试上限约束。{@code enabled} 默认关闭，关闭时任务直接 return。
 * cron 经本类 {@link SchedulingConfigurer} 从配置模型注册（无 {@code @Scheduled} 占位符）。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-24
 */
@Slf4j
@Component
public class ClientSecretExpiryReminderJob implements SchedulingConfigurer {

    /** 汇总告警最多列出的明细条数，超出部分折叠为计数。 */
    private static final int MAX_SUMMARY_ITEMS = 10;

    private final ClientSecretExpiryReminderProperties properties;
    private final ClientSecretLifetimePolicyPort lifetimePolicy;
    private final Clock clock;
    private final ApplicationClientSecretRepository clientSecretRepository;
    private final ApplicationRepository applicationRepository;
    private final ClientSecretExpiryNoticeRepository noticeRepository;
    private final ClientSecretJobLease lease;
    private final ClientSecretExpiryAlertSender sender;
    private final Counter sentCounter;
    private final Counter failedCounter;
    private final AtomicLong lastSuccessTimestamp = new AtomicLong();

    /**
     * 创建到期提醒任务。
     *
     * @param properties            提醒配置
     * @param lifetimePolicy        密钥寿命策略端口（maxLifetime）
     * @param clock                 提醒任务时钟
     * @param clientSecretRepository 客户端密钥仓储
     * @param applicationRepository 应用仓储（appName 取数）
     * @param noticeRepository      提醒台账仓储
     * @param lease                 多实例租约
     * @param sender                通知发送器
     * @param meterRegistry         指标注册器
     */
    public ClientSecretExpiryReminderJob(ClientSecretExpiryReminderProperties properties,
                                         ClientSecretLifetimePolicyPort lifetimePolicy,
                                         @Qualifier("clientSecretExpiryReminderClock") Clock clock,
                                         ApplicationClientSecretRepository clientSecretRepository,
                                         ApplicationRepository applicationRepository,
                                         ClientSecretExpiryNoticeRepository noticeRepository,
                                         ClientSecretJobLease lease,
                                         ClientSecretExpiryAlertSender sender,
                                         MeterRegistry meterRegistry) {
        this.properties = properties;
        this.lifetimePolicy = lifetimePolicy;
        this.clock = clock;
        this.clientSecretRepository = clientSecretRepository;
        this.applicationRepository = applicationRepository;
        this.noticeRepository = noticeRepository;
        this.lease = lease;
        this.sender = sender;
        this.sentCounter = Counter.builder("iam.client_secret.reminder.sent_total").register(meterRegistry);
        this.failedCounter = Counter.builder("iam.client_secret.reminder.failed_total").register(meterRegistry);
        Gauge.builder("iam.client_secret.reminder.last_success_timestamp", lastSuccessTimestamp, AtomicLong::get)
                .register(meterRegistry);
    }

    /**
     * 按配置模型注册每日扫描任务（cron 来自 {@code spark.iam.client-secret.expiry-reminder.cron}）。
     *
     * @param registrar 调度注册器
     */
    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addCronTask(this::scan, properties.getCron());
    }

    /**
     * 单轮扫描：租约内完成「即将到期提醒 + 已到期汇总告警」，全程幂等可重入。
     */
    public void scan() {
        if (!properties.isEnabled()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (!lease.tryAcquire(properties.getInstanceId(), now,
                now.plusSeconds(properties.getLeaseSeconds()))) {
            return;
        }
        try {
            remindDueSecrets(now);
            lastSuccessTimestamp.set(System.currentTimeMillis());
        } catch (RuntimeException exception) {
            failedCounter.increment();
            log.warn("客户端密钥到期提醒任务失败", exception);
        } finally {
            try {
                lease.release(properties.getInstanceId(), now);
            } catch (RuntimeException exception) {
                failedCounter.increment();
                log.warn("客户端密钥到期提醒任务释放租约失败", exception);
            }
        }
    }

    private void remindDueSecrets(LocalDateTime now) {
        List<ApplicationClientSecret> actives = clientSecretRepository.listActiveForExpiryScan(now);
        if (actives.isEmpty()) {
            return;
        }
        Duration maxLifetime = lifetimePolicy.maxLifetime();
        List<ApplicationClientSecret> expired = new ArrayList<>();
        for (ApplicationClientSecret secret : actives) {
            LocalDateTime effective = effectiveExpiresAt(secret, maxLifetime);
            if (effective == null) {
                // 缺 issued_at 无法锚定有效到期：不提醒也不误报，交人工核查。
                log.warn("密钥行缺少签发时间，跳过到期提醒 | secretId={} appId={}", secret.getId(), secret.getAppId());
                continue;
            }
            Duration remaining = Duration.between(now, effective);
            if (remaining.isZero() || remaining.isNegative()) {
                expired.add(secret);
            } else {
                remindOne(secret, effective, remaining, now);
            }
        }
        alertExpiredSecrets(expired, maxLifetime, now);
    }

    /**
     * 对一把即将到期的密钥发送提醒：只发「满足条件的最小未提醒阈值」。
     *
     * <p>占位 → 发送 → 收尾全程幂等：唯一键兜底并发占位；SENT 组合不重发；
     * 失败留台账待下一轮重试（上限内）。</p>
     */
    private void remindOne(ApplicationClientSecret secret, LocalDateTime effective,
                           Duration remaining, LocalDateTime now) {
        Integer target = null;
        for (Integer threshold : properties.sortedThresholdDays()) {
            // 阈值含边界：剩余 <= 阈值天数即触发（0014 口径）。
            if (remaining.compareTo(Duration.ofDays(threshold)) <= 0) {
                target = threshold;
                break;
            }
        }
        if (target == null) {
            return;
        }
        if (noticeRepository.hasSentNotice(secret.getId(), target, effective)) {
            return;
        }
        ClientSecretExpiryNotice notice = noticeRepository
                .getBySecretAndThreshold(secret.getId(), target, effective);
        if (notice == null) {
            notice = new ClientSecretExpiryNotice()
                    .setSecretId(secret.getId())
                    .setAppId(secret.getAppId())
                    .setTenantId(secret.getTenantId())
                    .setThresholdDays(target)
                    .setExpirySnapshot(effective)
                    .setChannel(ClientSecretExpiryNotice.CHANNEL_ALARM)
                    .setStatus(ClientSecretExpiryNotice.STATUS_PENDING)
                    .setAttemptCount(0)
                    .setCreatedAt(now);
            if (!noticeRepository.tryInsertPending(notice)) {
                // 并发占位：另一实例刚插入；重读一次，若已 SENT 则让位，不重复发送。
                notice = noticeRepository.getBySecretAndThreshold(secret.getId(), target, effective);
                if (notice == null || ClientSecretExpiryNotice.STATUS_SENT.equals(notice.getStatus())) {
                    return;
                }
            }
        }
        if (notice.getAttemptCount() != null
                && notice.getAttemptCount() >= ClientSecretExpiryReminderProperties.MAX_SEND_ATTEMPTS) {
            log.warn("密钥到期提醒超过重试上限，留待人工核查 | secretId={} appId={} threshold={}",
                    secret.getId(), secret.getAppId(), target);
            return;
        }
        long remainingDays = remainingDaysCeil(remaining);
        boolean sent = sender.sendExpiryReminder(secret.getAppId(), resolveAppName(secret.getAppId()),
                secret.getSecretHint(), secret.getIssuedAt(), effective, remainingDays, target);
        if (sent) {
            noticeRepository.markSent(notice.getId(), now, now);
            sentCounter.increment();
            log.info("密钥到期提醒已发送 | appId={} threshold={} expiresAt={}",
                    secret.getAppId(), target, effective);
        } else {
            noticeRepository.markFailed(notice.getId(), now);
            failedCounter.increment();
        }
    }

    /**
     * 已到期未轮换的 ACTIVE 密钥每日汇总告警（每日一条是有意重复，不写提醒台账）。
     */
    private void alertExpiredSecrets(List<ApplicationClientSecret> expired, Duration maxLifetime,
                                     LocalDateTime now) {
        if (expired.isEmpty()) {
            return;
        }
        List<String> lines = new ArrayList<>();
        int shown = Math.min(expired.size(), MAX_SUMMARY_ITEMS);
        for (ApplicationClientSecret secret : expired.subList(0, shown)) {
            LocalDateTime effective = effectiveExpiresAt(secret, maxLifetime);
            long overdueDays = effective == null ? 0
                    : remainingDaysCeil(Duration.between(effective, now));
            lines.add(ClientSecretExpiryAlertSender.formatExpiredItem(secret.getAppId(),
                    resolveAppName(secret.getAppId()), secret.getSecretHint(), effective, overdueDays));
        }
        if (sender.sendExpiredSummary(expired.size(), lines)) {
            log.info("到期未轮换汇总告警已发送 | count={} shown={}", expired.size(), shown);
        }
    }

    /**
     * 有效到期：{@code min(expires_at, issued_at + maxLifetime)}；
     * {@code expires_at} 为 NULL 的存量行按 {@code issued_at + maxLifetime}（min 结果一致）；
     * 缺 {@code issued_at} 返回 {@code null}（调用方跳过并告警日志）。
     */
    private LocalDateTime effectiveExpiresAt(ApplicationClientSecret secret, Duration maxLifetime) {
        if (secret == null || secret.getIssuedAt() == null) {
            return null;
        }
        LocalDateTime issuedBased = secret.getIssuedAt().plus(maxLifetime);
        if (secret.getExpiresAt() == null) {
            return issuedBased;
        }
        return secret.getExpiresAt().isBefore(issuedBased) ? secret.getExpiresAt() : issuedBased;
    }

    /**
     * 剩余/已过天数（向上取整，最小为 1）：提醒文案按「实际剩余天数」口径。
     */
    private long remainingDaysCeil(Duration duration) {
        long seconds = duration.getSeconds();
        return seconds <= 0 ? 1 : (seconds + 86399) / 86400;
    }

    private String resolveAppName(String appId) {
        Application application = applicationRepository.getByAppId(appId);
        if (application != null && StringUtils.isNotBlank(application.getAppName())) {
            return application.getAppName();
        }
        return appId;
    }
}
