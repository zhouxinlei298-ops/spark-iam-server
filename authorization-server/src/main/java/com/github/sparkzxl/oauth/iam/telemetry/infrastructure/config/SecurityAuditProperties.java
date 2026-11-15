package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>
 * 安全审计 Outbox 配置。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@ConfigurationProperties(prefix = "spark-iam.security-audit")
public class SecurityAuditProperties {

    private boolean enabled;
    private boolean bffTenantSwitchIngressEnabled;
    private String bffTenantSwitchIngressServiceToken;
    private String referenceHmacSecret;
    private int pollBatchSize = 50;
    private int maxRetryAttempts = 10;
    private long retryDelaySeconds = 30L;
    private long claimTimeoutSeconds = 300L;

    /**
     * 判断启用。
     *
     * @return 是否成功
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置启用。
     *
     * @param enabled 启用标记
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 判断是否启用 BFF 租户切换安全审计 ingress。
     *
     * @return 启用时为 true
     */
    public boolean isBffTenantSwitchIngressEnabled() {
        return bffTenantSwitchIngressEnabled;
    }

    /**
     * 设置是否启用 BFF 租户切换安全审计 ingress。
     *
     * @param bffTenantSwitchIngressEnabled 启用标识
     */
    public void setBffTenantSwitchIngressEnabled(boolean bffTenantSwitchIngressEnabled) {
        this.bffTenantSwitchIngressEnabled = bffTenantSwitchIngressEnabled;
    }

    /**
     * 获取 BFF 到审计 ingress 的服务凭据。
     *
     * @return 服务凭据
     */
    public String getBffTenantSwitchIngressServiceToken() {
        return bffTenantSwitchIngressServiceToken;
    }

    /**
     * 设置 BFF 到审计 ingress 的服务凭据。
     *
     * @param bffTenantSwitchIngressServiceToken 服务凭据
     */
    public void setBffTenantSwitchIngressServiceToken(String bffTenantSwitchIngressServiceToken) {
        this.bffTenantSwitchIngressServiceToken = bffTenantSwitchIngressServiceToken;
    }

    /**
     * 获取安全审计 opaque reference 的 HMAC 密钥。
     *
     * @return Base64 编码的部署私有密钥
     */
    public String getReferenceHmacSecret() {
        return referenceHmacSecret;
    }

    /**
     * 设置安全审计 opaque reference 的 HMAC 密钥。
     *
     * @param referenceHmacSecret Base64 编码的部署私有密钥
     */
    public void setReferenceHmacSecret(String referenceHmacSecret) {
        this.referenceHmacSecret = referenceHmacSecret;
    }

    /**
     * 获取Poll批量Size。
     *
     * @return 受影响行数
     */
    public int getPollBatchSize() {
        return pollBatchSize;
    }

    /**
     * 设置Poll批量Size。
     *
     * @param pollBatchSize poll批量Size参数
     */
    public void setPollBatchSize(int pollBatchSize) {
        this.pollBatchSize = pollBatchSize;
    }

    /**
     * 获取最大Retry尝试。
     *
     * @return 受影响行数
     */
    public int getMaxRetryAttempts() {
        return maxRetryAttempts;
    }

    /**
     * 设置最大Retry尝试。
     *
     * @param maxRetryAttempts 最大Retry尝试参数
     */
    public void setMaxRetryAttempts(int maxRetryAttempts) {
        this.maxRetryAttempts = maxRetryAttempts;
    }

    /**
     * 获取RetryDelaySeconds。
     *
     * @return 受影响行数
     */
    public long getRetryDelaySeconds() {
        return retryDelaySeconds;
    }

    /**
     * 设置RetryDelaySeconds。
     *
     * @param retryDelaySeconds retryDelaySeconds参数
     */
    public void setRetryDelaySeconds(long retryDelaySeconds) {
        this.retryDelaySeconds = retryDelaySeconds;
    }

    /**
     * 获取声明TimeoutSeconds。
     *
     * @return 受影响行数
     */
    public long getClaimTimeoutSeconds() {
        return claimTimeoutSeconds;
    }

    /**
     * 设置声明TimeoutSeconds。
     *
     * @param claimTimeoutSeconds 声明TimeoutSeconds参数
     */
    public void setClaimTimeoutSeconds(long claimTimeoutSeconds) {
        this.claimTimeoutSeconds = claimTimeoutSeconds;
    }
}
