package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import java.time.Duration;
import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>
 * Passkey 部署级参数。
 * </p>
 * <p>
 * RP 的 {@code rp_id}/{@code origins} 已落库为租户级一行（{@code tenant_passkey_config}），
 * 因此本类不再承载 {@code clients} 映射；仅保留 {@code max-credentials} 作为部署级上限。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 20:40:00
 */
@Getter
@ConfigurationProperties(prefix = "spark-iam.passkey")
public class ApolloWebAuthnRpProperties {

    private static final int DEFAULT_MAX_CREDENTIALS = 10;
    private static final Duration DEFAULT_CHALLENGE_TTL = Duration.ofMinutes(2);
    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(2);
    private static final Duration MAX_CHALLENGE_TTL = Duration.ofMinutes(5);

    /**
     * 每个用户允许登记的 Passkey 数量上限。
     */
    private int maxCredentials = DEFAULT_MAX_CREDENTIALS;
    /**
     * challenge 存储上限；ceremony 请求值不得超过该值。
     */
    private Duration challengeTtl = DEFAULT_CHALLENGE_TTL;
    /**
     * 浏览器 ceremony timeout；不得超过 challenge TTL。
     */
    private Duration timeout = DEFAULT_TIMEOUT;

    /**
     * 设置最大凭证。
     *
     * @param maxCredentials 最大凭证参数
     */
    public void setMaxCredentials(int maxCredentials) {
        if (maxCredentials < 1 || maxCredentials > 100) {
            throw new IllegalArgumentException(
                    "spark-iam.passkey.max-credentials must be between 1 and 100");
        }
        this.maxCredentials = maxCredentials;
    }

    /**
     * 设置挑战TTL。
     *
     * @param challengeTtl 挑战TTL参数
     */
    public void setChallengeTtl(Duration challengeTtl) {
        if (challengeTtl == null || challengeTtl.isNegative() || challengeTtl.isZero()
                || challengeTtl.compareTo(MAX_CHALLENGE_TTL) > 0) {
            throw new IllegalArgumentException(
                    "spark-iam.passkey.challenge-ttl must be between 1 second and 5 minutes");
        }
        this.challengeTtl = challengeTtl;
    }

    /**
     * 设置Timeout。
     *
     * @param timeout timeout参数
     */
    public void setTimeout(Duration timeout) {
        if (timeout == null || timeout.isNegative() || timeout.isZero()
                || timeout.compareTo(this.challengeTtl) > 0) {
            throw new IllegalArgumentException(
                    "spark-iam.passkey.timeout must be positive and not exceed challenge-ttl");
        }
        this.timeout = timeout;
    }

}
