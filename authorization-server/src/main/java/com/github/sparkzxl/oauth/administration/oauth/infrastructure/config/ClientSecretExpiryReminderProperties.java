package com.github.sparkzxl.oauth.administration.oauth.infrastructure.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import javax.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 客户端密钥到期提醒配置（0014 到期治理）。
 * </p>
 *
 * <p>{@code enabled} 默认关闭：先上代码、配置评估后灰度开启（test/dev 先行，prod 后开）；
 * 关闭时任务直接 return，不抢占租约也不读库。任务调度经 {@code ClientSecretExpiryReminderJob}
 * 以本配置的 cron 注册（配置模型承担，不散落 {@code @Scheduled} 占位符）。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-24
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "spark.iam.client-secret.expiry-reminder")
public class ClientSecretExpiryReminderProperties {

    /** 租约时长上限（秒），约束单次扫描的持锁时间。 */
    public static final int MAX_LEASE_SECONDS = 3600;

    /** 单条提醒的最大发送尝试次数（含失败），超过后不再自动重试、留待人工核查。 */
    public static final int MAX_SEND_ATTEMPTS = 3;

    /** 提醒任务总开关，默认关闭。 */
    private boolean enabled = false;

    /** 每日扫描 cron（服务器本地时间，与 {@code LocalDateTime.now()} 口径一致）。 */
    private String cron = "0 0 9 * * ?";

    /** 提前提醒天数阈值，默认 30/7/1；必须为正且不重复（任务内升序处理）。 */
    private List<Integer> thresholdDays = new ArrayList<>(Arrays.asList(30, 7, 1));

    /** 多实例 lease 时长（秒）。 */
    private int leaseSeconds = 300;

    /** 运维告警 robot 标识；复用现有 error robot（0014 裁决 Q7=B）。 */
    private String robotId = "error";

    @Value("${spark.iam.client-secret.expiry-reminder.instance-id:${HOSTNAME:${spring.application.name}}}")
    private String instanceId;

    /**
     * 启动期校验配置：cron 非空、阈值非空且为正且不重复、租约时长在界内、robot 标识非空。
     */
    @PostConstruct
    void validate() {
        if (cron == null || cron.trim().isEmpty()) {
            throw new IllegalStateException("spark.iam.client-secret.expiry-reminder.cron must not be blank");
        }
        if (thresholdDays == null || thresholdDays.isEmpty()) {
            throw new IllegalStateException(
                    "spark.iam.client-secret.expiry-reminder.threshold-days must not be empty");
        }
        if (thresholdDays.stream().anyMatch(days -> days == null || days <= 0)) {
            throw new IllegalStateException("spark.iam.client-secret.expiry-reminder.threshold-days must be positive");
        }
        if (thresholdDays.stream().distinct().count() != thresholdDays.size()) {
            throw new IllegalStateException(
                    "spark.iam.client-secret.expiry-reminder.threshold-days must not contain duplicates");
        }
        if (leaseSeconds < 1 || leaseSeconds > MAX_LEASE_SECONDS) {
            throw new IllegalStateException(
                    "spark.iam.client-secret.expiry-reminder.lease-seconds must be between 1 and "
                            + MAX_LEASE_SECONDS);
        }
        if (robotId == null || robotId.trim().isEmpty()) {
            throw new IllegalStateException("spark.iam.client-secret.expiry-reminder.robot-id must not be blank");
        }
    }

    /**
     * 升序去重后的提醒阈值（任务按「满足条件的最小未提醒阈值」选取）。
     *
     * @return 升序阈值列表
     */
    public List<Integer> sortedThresholdDays() {
        return thresholdDays.stream().sorted().distinct().collect(Collectors.toList());
    }
}
