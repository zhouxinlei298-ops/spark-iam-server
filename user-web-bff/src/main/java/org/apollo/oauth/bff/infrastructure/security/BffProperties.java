package org.apollo.oauth.bff.infrastructure.security;

import java.time.Duration;
import org.apollo.oauth.sharedkernel.oauth.OauthConstant;
import org.apollo.oauth.sharedkernel.storage.StorageMode;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * BFF配置属性。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-07-23 14:01:03
 */
@ConfigurationProperties(prefix = "spark-iam.bff")
public class BffProperties {

    private boolean enabled;
    private String registrationId = OauthConstant.APP_ID_MASTER;
    private StorageMode storageMode = StorageMode.REDIS;
    private String defaultTenantId = "master";
    private Duration stateTtl = Duration.ofMinutes(5);
    private String cookieName = BffSessionCookieService.DEFAULT_COOKIE_NAME;
    private boolean cookieSecure = true;
    private Duration sessionTtl = Duration.ofHours(8);
    private Duration tokenRefreshSkew = Duration.ofSeconds(30);
    private Duration refreshLockTtl = Duration.ofSeconds(10);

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
     * 获取注册ID。
     *
     * @return 字符串结果
     */
    public String getRegistrationId() {
        return registrationId;
    }

    /**
     * 设置注册ID。
     *
     * @param registrationId 注册ID
     */
    public void setRegistrationId(String registrationId) {
        this.registrationId = registrationId;
    }

    /**
     * 获取存储Mode。
     *
     * @return 处理结果
     */
    public StorageMode getStorageMode() {
        return storageMode;
    }

    /**
     * 设置存储Mode。
     *
     * @param storageMode 存储Mode参数
     */
    public void setStorageMode(StorageMode storageMode) {
        this.storageMode = storageMode;
    }

    /**
     * 获取默认租户ID。
     *
     * @return 字符串结果
     */
    public String getDefaultTenantId() {
        return defaultTenantId;
    }

    /**
     * 设置默认租户ID。
     *
     * @param defaultTenantId 默认租户ID
     */
    public void setDefaultTenantId(String defaultTenantId) {
        this.defaultTenantId = defaultTenantId;
    }

    /**
     * 获取StateTTL。
     *
     * @return 处理结果
     */
    public Duration getStateTtl() {
        return stateTtl;
    }

    /**
     * 设置StateTTL。
     *
     * @param stateTtl stateTTL参数
     */
    public void setStateTtl(Duration stateTtl) {
        this.stateTtl = stateTtl;
    }

    /**
     * 获取Cookie名称。
     *
     * @return 字符串结果
     */
    public String getCookieName() {
        return cookieName;
    }

    /**
     * 设置Cookie名称。
     *
     * @param cookieName cookie名称参数
     */
    public void setCookieName(String cookieName) {
        this.cookieName = cookieName;
    }

    /**
     * 判断Cookie安全。
     *
     * @return 是否成功
     */
    public boolean isCookieSecure() {
        return cookieSecure;
    }

    /**
     * 设置Cookie安全。
     *
     * @param cookieSecure cookie安全参数
     */
    public void setCookieSecure(boolean cookieSecure) {
        this.cookieSecure = cookieSecure;
    }

    /**
     * 获取会话TTL。
     *
     * @return 处理结果
     */
    public Duration getSessionTtl() {
        return sessionTtl;
    }

    /**
     * 设置会话TTL。
     *
     * @param sessionTtl 会话TTL参数
     */
    public void setSessionTtl(Duration sessionTtl) {
        this.sessionTtl = sessionTtl;
    }

    /**
     * 获取ken刷新Skew。
     *
     * @return 处理结果
     */
    public Duration getTokenRefreshSkew() {
        return tokenRefreshSkew;
    }

    /**
     * 设置ken刷新Skew。
     *
     * @param tokenRefreshSkew 令牌刷新Skew参数
     */
    public void setTokenRefreshSkew(Duration tokenRefreshSkew) {
        this.tokenRefreshSkew = tokenRefreshSkew;
    }

    /**
     * 获取刷新锁TTL。
     *
     * @return 处理结果
     */
    public Duration getRefreshLockTtl() {
        return refreshLockTtl;
    }

    /**
     * 设置刷新锁TTL。
     *
     * @param refreshLockTtl 刷新锁TTL参数
     */
    public void setRefreshLockTtl(Duration refreshLockTtl) {
        this.refreshLockTtl = refreshLockTtl;
    }

}
