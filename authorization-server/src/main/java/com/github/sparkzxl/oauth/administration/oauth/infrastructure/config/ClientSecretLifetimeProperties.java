package com.github.sparkzxl.oauth.administration.oauth.infrastructure.config;

import java.time.Duration;
import javax.annotation.PostConstruct;
import com.github.sparkzxl.oauth.administration.oauth.application.port.ClientSecretLifetimePolicyPort;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 应用客户端密钥最长寿命配置。
 * </p>
 *
 * <p>客户端密钥的有效到期时间取 {@code min(expires_at, issued_at + maxLifetime)}。
 * {@code expires_at} 是管理端填写的到期时间，{@code issued_at} 锚点上的绝对上限在
 * 读取侧强制生效，改库把 {@code expires_at} 往后延也无法突破。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-24
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "spark.iam.client-secret")
public class ClientSecretLifetimeProperties implements ClientSecretLifetimePolicyPort {

    /** 客户端密钥自签发起的最长有效期，默认 180 天。 */
    private Duration maxLifetime = Duration.ofDays(180);

    /** 轮换宽限：旧密钥轮换后的到期下限（{@code max(原到期, 轮换+该值)}），默认 24 小时。 */
    private Duration rotationGrace = Duration.ofHours(24);

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration maxLifetime() {
        return maxLifetime;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration rotationGrace() {
        return rotationGrace;
    }

    /**
     * 启动期校验寿命配置：最长有效期必须为正；轮换宽限必须为正且不超过最长有效期。
     */
    @PostConstruct
    void validate() {
        if (maxLifetime == null || maxLifetime.isZero() || maxLifetime.isNegative()) {
            throw new IllegalStateException("spark.iam.client-secret.max-lifetime must be positive");
        }
        if (rotationGrace == null || rotationGrace.isZero() || rotationGrace.isNegative()) {
            throw new IllegalStateException("spark.iam.client-secret.rotation-grace must be positive");
        }
        if (rotationGrace.compareTo(maxLifetime) > 0) {
            throw new IllegalStateException("spark.iam.client-secret.rotation-grace must not exceed max-lifetime");
        }
    }
}
