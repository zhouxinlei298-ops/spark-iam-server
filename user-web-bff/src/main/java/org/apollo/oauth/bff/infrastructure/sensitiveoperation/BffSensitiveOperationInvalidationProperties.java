package org.apollo.oauth.bff.infrastructure.sensitiveoperation;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>
 * BFF 敏感操作上下文作废入口配置。
 * </p>
 *
 * <p>默认关闭。启用后必须配置部署本地作废端点与 BFF 服务凭据（与授权服务器
 * {@code spark-iam.sensitive-operation.context-invalidation.service-token} 同值）；
 * 凭据不允许进入日志、响应或事件正文。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@ConfigurationProperties(prefix = "spark-iam.bff.sensitive-operation-invalidation")
public class BffSensitiveOperationInvalidationProperties {

    private boolean enabled;
    private URI invalidationUri;
    private String serviceToken;
    private Duration connectTimeout = Duration.ofSeconds(2);
    private Duration readTimeout = Duration.ofSeconds(5);

    /**
     * 判断是否启用 BFF 敏感操作上下文作废。
     *
     * @return 启用时为 true
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置是否启用 BFF 敏感操作上下文作废。
     *
     * @param enabled 启用标识
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 获取部署本地作废端点地址。
     *
     * @return 作废端点地址
     */
    public URI getInvalidationUri() {
        return invalidationUri;
    }

    /**
     * 设置部署本地作废端点地址。
     *
     * @param invalidationUri 作废端点地址
     */
    public void setInvalidationUri(URI invalidationUri) {
        this.invalidationUri = invalidationUri;
    }

    /**
     * 获取 BFF 到作废端点的服务凭据。
     *
     * @return 服务凭据
     */
    public String getServiceToken() {
        return serviceToken;
    }

    /**
     * 设置 BFF 到作废端点的服务凭据。
     *
     * @param serviceToken 服务凭据
     */
    public void setServiceToken(String serviceToken) {
        this.serviceToken = serviceToken;
    }

    /**
     * 获取连接超时。
     *
     * @return 连接超时
     */
    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    /**
     * 设置连接超时。
     *
     * @param connectTimeout 连接超时
     */
    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    /**
     * 获取读取超时。
     *
     * @return 读取超时
     */
    public Duration getReadTimeout() {
        return readTimeout;
    }

    /**
     * 设置读取超时。
     *
     * @param readTimeout 读取超时
     */
    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }
}
