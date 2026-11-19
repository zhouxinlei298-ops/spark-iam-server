package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 受管签名密钥运行时配置。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Setter
@Getter
@ConfigurationProperties(prefix = "spark.iam.authorization-server.signing-key.managed")
@Component
public class ManagedSigningKeyProperties {
    private boolean enabled;
    private String privateKeyRoot;

    /**
     * requirePrivate键根。
     *
     * @return 字符串结果
     */
    public String requirePrivateKeyRoot() {
        if (privateKeyRoot == null || privateKeyRoot.trim().isEmpty()) {
            throw new IllegalStateException(
                    "spark.iam.authorization-server.signing-key.managed.private-key-root must be configured");
        }
        return privateKeyRoot.trim();
    }
}
