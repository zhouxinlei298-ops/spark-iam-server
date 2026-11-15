package com.github.sparkzxl.oauth.bff.infrastructure.audit;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>
 * BFF 租户切换安全审计入口配置。
 * </p>
 *
 * <p>默认关闭。启用后必须配置部署本地审计入口、BFF 服务凭据和幂等键派生密钥；
 * 三者均不允许进入日志、响应或事件正文。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-16
 */
@ConfigurationProperties(prefix = "spark-iam.bff.security-audit")
public class BffSecurityAuditProperties {

    private boolean enabled;
    private URI ingressUri;
    private String serviceToken;
    private String idempotencyKeySecret;
    private Duration connectTimeout = Duration.ofSeconds(2);
    private Duration readTimeout = Duration.ofSeconds(5);

    /**
     * 判断是否启用 BFF 租户切换可靠安全审计。
     *
     * @return 启用时为 true
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置是否启用 BFF 租户切换可靠安全审计。
     *
     * @param enabled 启用标识
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 获取部署本地可靠审计入口地址。
     *
     * @return 审计入口地址
     */
    public URI getIngressUri() {
        return ingressUri;
    }

    /**
     * 设置部署本地可靠审计入口地址。
     *
     * @param ingressUri 审计入口地址
     */
    public void setIngressUri(URI ingressUri) {
        this.ingressUri = ingressUri;
    }

    /**
     * 获取 BFF 到审计入口的服务凭据。
     *
     * @return 服务凭据
     */
    public String getServiceToken() {
        return serviceToken;
    }

    /**
     * 设置 BFF 到审计入口的服务凭据。
     *
     * @param serviceToken 服务凭据
     */
    public void setServiceToken(String serviceToken) {
        this.serviceToken = serviceToken;
    }

    /**
     * 获取用于派生不可逆幂等键的 BFF 私有密钥。
     *
     * @return 幂等键派生密钥
     */
    public String getIdempotencyKeySecret() {
        return idempotencyKeySecret;
    }

    /**
     * 设置用于派生不可逆幂等键的 BFF 私有密钥。
     *
     * @param idempotencyKeySecret 幂等键派生密钥
     */
    public void setIdempotencyKeySecret(String idempotencyKeySecret) {
        this.idempotencyKeySecret = idempotencyKeySecret;
    }

    /**
     * 获取审计 ingress 连接超时时间。
     *
     * @return 连接超时时间
     */
    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    /**
     * 设置审计 ingress 连接超时时间。
     *
     * @param connectTimeout 连接超时时间
     */
    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    /**
     * 获取审计 ingress 读取超时时间。
     *
     * @return 读取超时时间
     */
    public Duration getReadTimeout() {
        return readTimeout;
    }

    /**
     * 设置审计 ingress 读取超时时间。
     *
     * @param readTimeout 读取超时时间
     */
    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }
}
