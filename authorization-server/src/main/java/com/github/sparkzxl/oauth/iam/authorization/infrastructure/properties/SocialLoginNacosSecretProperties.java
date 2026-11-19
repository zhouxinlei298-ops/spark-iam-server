package com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Social document 配置；material 不再由此 Properties 读取或验证。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SocialSecretStoreCipher
 * @since 2026-10-07
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark.iam.social-login.secret-store.nacos")
public class SocialLoginNacosSecretProperties {

    private boolean enabled;
    private String group = "APOLLO_SOCIAL_LOGIN_SECRET";
    private String dataIdPrefix = "apollo-oauth-social-secret";
    private long timeoutMillis = 3000L;
}
