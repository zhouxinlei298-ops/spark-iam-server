package com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties;

import java.time.Duration;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 授权交互内 TOTP 绑定的配置。
 * </p>
 *
 * <p>待确认绑定材料的加密不再单独配置密钥：与已绑定 TOTP secret 共用
 * {@code spark.iam.security.keyring} 中的 {@code VERIFICATION_SECRET_ENCRYPTION} 用途，
 * 避免同一信任域出现两套密钥与两套加解密实现。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-15
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark-iam.authorization-server.totp-enrollment")
public class TotpEnrollmentProperties {

    /**
     * 是否允许在授权交互内完成 TOTP 绑定；关闭时框架保持"需要先完成绑定"的 fail-closed 结果。
     */
    private boolean enabled = true;
    /**
     * 待确认绑定的有效期。
     */
    private Duration ttl = Duration.ofMinutes(5);
    /**
     * 同一次交互允许的连续失败次数上限，达到上限即作废本次待确认绑定。
     */
    private int maxAttempts = 5;

    /**
     * 判断配置是否可用于交互内绑定
     *
     * @return 已启用且有效期与失败上限合法时返回 {@code true}
     */
    public boolean isReady() {
        return enabled && ttl != null && !ttl.isZero() && !ttl.isNegative() && maxAttempts > 0;
    }
}
