package org.apollo.oauth.bootstrap.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 可信退出意图签发配置。
 *
 * <p>默认关闭；启用时必须提供至少 32 字节服务凭据，否则签发端点不可用。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
@ConfigurationProperties(prefix = "spark-iam.logout-intent")
public class TrustedLogoutIntentProperties {

    private boolean enabled;
    private String serviceToken;
    private int ttlSeconds = 300;

    /**
     * 允许可信退出意图的客户端白名单；默认空表示全部仍要求确认。
     */
    private java.util.List<String> trustedClients = new java.util.ArrayList<>();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getServiceToken() {
        return serviceToken;
    }

    public void setServiceToken(String serviceToken) {
        this.serviceToken = serviceToken;
    }

    public java.util.List<String> getTrustedClients() {
        return trustedClients;
    }

    public void setTrustedClients(java.util.List<String> trustedClients) {
        this.trustedClients = trustedClients == null
                ? new java.util.ArrayList<>() : trustedClients;
    }

    public int getTtlSeconds() {
        return ttlSeconds;
    }

    public void setTtlSeconds(int ttlSeconds) {
        this.ttlSeconds = ttlSeconds <= 0 ? 300 : ttlSeconds;
    }
}
