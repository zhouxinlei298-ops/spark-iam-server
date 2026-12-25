package com.github.sparkzxl.oauth.administration.oauth.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 客户端密钥到期提醒任务的基础设施装配。
 *
 * <p>调度（cron）经 {@code ClientSecretExpiryReminderJob} 的 SchedulingConfigurer 注册；
 * 全局 {@code @EnableScheduling} 由 bootstrap 承担。时钟独立成 Bean 供测试注入固定时间，
 * 服务器本地时区与 {@code LocalDateTime.now()} 口径一致（cron 语义一致）。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
@Configuration(proxyBeanMethods = false)
public class ClientSecretExpiryReminderConfiguration {

    /**
     * 提醒任务时钟。
     *
     * @return 服务器默认时区时钟
     */
    @Bean("clientSecretExpiryReminderClock")
    public Clock clientSecretExpiryReminderClock() {
        return Clock.systemDefaultZone();
    }
}
