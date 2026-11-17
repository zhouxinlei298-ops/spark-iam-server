package com.github.sparkzxl.oauth.administration.principal.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 撤销执行的有界重试策略；默认关闭，开关不能替代撤销适配器的就绪证明。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark.iam.public-account.revocation")
public class PublicPasswordResetRevocationProperties {
    private boolean enabled;
    private int maxAttempts = 5;
    private int leaseSeconds = 60;
    private int retryDelaySeconds = 30;
    private int transactionTimeoutSeconds = 15;

    private int batchSize = 20;
    private int pollDelayMillis = 5000;

    /**
     * 校验有界执行策略，在编排器与事务组件启动装配时复用。
     */
    public void validate() {
        if (batchSize < 1 || batchSize > 100 || pollDelayMillis < 1000 || pollDelayMillis > 60000
                || maxAttempts < 1 || maxAttempts > 20 || leaseSeconds < 5 || leaseSeconds > 300
                || retryDelaySeconds < 1 || retryDelaySeconds > 3600
                || transactionTimeoutSeconds < 1 || transactionTimeoutSeconds > 30
                || transactionTimeoutSeconds >= leaseSeconds) {
            throw new IllegalArgumentException("invalid password reset revocation policy");
        }
    }
}
