package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * IAM 可观测性事件留存任务的基础设施装配。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-04 09:45:00
 */
@Configuration
public class IamObservabilityRetentionConfiguration {

    /**
     * iamObservabilityRetention时钟。
     *
     * @return 处理结果
     */
    @Bean("iamObservabilityRetentionClock")
    public Clock iamObservabilityRetentionClock() {
        return Clock.systemDefaultZone();
    }
}
