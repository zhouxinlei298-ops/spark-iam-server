package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.io.Serializable;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;

/**
 * 登录策略快照。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public final class LoginPolicySnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private final ApplicationId applicationId;
    private final TenantId tenantId;
    private final String applicationName;
    private final String applicationType;
    private final String icon;
    private final String enabledLoginMethods;
    private final ApplicationMfaPolicySnapshot mfaPolicy;
    private final boolean registrationEnabled;
    private final boolean passwordResetEnabled;
    private final boolean rememberMeEnabled;
    private final int rememberMeMaxAgeSeconds;

    /**
     * LoginPolicySnapshot构造器。
     *
     * @param applicationId       应用ID
     * @param tenantId            租户ID
     * @param applicationName     应用名称参数
     * @param applicationType     应用类型参数
     * @param icon                icon参数
     * @param enabledLoginMethods 启用登录Methods参数
     * @param mfaPolicy           MFA策略参数
     */
    public LoginPolicySnapshot(ApplicationId applicationId, TenantId tenantId, String applicationName,
                               String applicationType, String icon, String enabledLoginMethods,
                               ApplicationMfaPolicySnapshot mfaPolicy) {
        this(applicationId, tenantId, applicationName, applicationType, icon, enabledLoginMethods,
                mfaPolicy, true, true, false, 0);
    }

    /**
     * LoginPolicySnapshot构造器。
     *
     * @param applicationId           应用ID
     * @param tenantId                租户ID
     * @param applicationName         应用名称参数
     * @param applicationType         应用类型参数
     * @param icon                    icon参数
     * @param enabledLoginMethods     启用登录Methods参数
     * @param mfa                     MFA参数
     * @param registrationEnabled     注册启用参数
     * @param passwordResetEnabled    密码重置启用参数
     * @param rememberMeEnabled       rememberMe启用参数
     * @param rememberMeMaxAgeSeconds rememberMe最大AgeSeconds参数
     */
    public LoginPolicySnapshot(ApplicationId applicationId, TenantId tenantId, String applicationName,
                               String applicationType, String icon, String enabledLoginMethods,
                               Object mfa, boolean registrationEnabled, boolean passwordResetEnabled,
                               boolean rememberMeEnabled, int rememberMeMaxAgeSeconds) {
        if (applicationId == null || tenantId == null) {
            throw new IllegalArgumentException("applicationId and tenantId are required");
        }
        this.applicationId = applicationId;
        this.tenantId = tenantId;
        this.applicationName = applicationName;
        this.applicationType = applicationType;
        this.icon = icon;
        this.enabledLoginMethods = enabledLoginMethods;
        this.mfaPolicy = mfa instanceof ApplicationMfaPolicySnapshot ? (ApplicationMfaPolicySnapshot) mfa : null;
        this.registrationEnabled = registrationEnabled;
        this.passwordResetEnabled = passwordResetEnabled;
        this.rememberMeEnabled = rememberMeEnabled;
        this.rememberMeMaxAgeSeconds = rememberMeMaxAgeSeconds;
    }

    /**
     * 获取应用ID。
     *
     * @return 处理结果
     */
    public ApplicationId getApplicationId() {
        return applicationId;
    }

    /**
     * 获取租户ID。
     *
     * @return 处理结果
     */
    public TenantId getTenantId() {
        return tenantId;
    }

    /**
     * 获取应用名称。
     *
     * @return 字符串结果
     */
    public String getApplicationName() {
        return applicationName;
    }

    /**
     * 获取应用类型。
     *
     * @return 字符串结果
     */
    public String getApplicationType() {
        return applicationType;
    }

    /**
     * 获取Icon。
     *
     * @return 字符串结果
     */
    public String getIcon() {
        return icon;
    }

    /**
     * 获取启用登录Methods。
     *
     * @return 字符串结果
     */
    public String getEnabledLoginMethods() {
        return enabledLoginMethods;
    }

    /**
     * 判断策略是否允许用户名密码登录
     *
     * @return 允许密码登录时返回 {@code true}
     */
    public boolean isPasswordLoginEnabled() {
        return TenantLoginMethod.contains(enabledLoginMethods, TenantLoginMethod.PASSWORD);
    }

    /**
     * 判断策略是否允许社交身份登录
     *
     * @return 允许社交登录时返回 {@code true}
     */
    public boolean isSocialLoginEnabled() {
        return TenantLoginMethod.contains(enabledLoginMethods, TenantLoginMethod.SOCIAL);
    }

    /**
     * 登录场景的三维 MFA 策略，可能为 null（未配置 MFA）。
     *
     * @return MFA 策略快照
     */
    public ApplicationMfaPolicySnapshot getMfaPolicy() {
        return mfaPolicy;
    }

    /**
     * 判断MFA必填。
     *
     * @return 是否成功
     */
    public boolean isMfaRequired() {
        return mfaPolicy != null && mfaPolicy.isActive();
    }

    /**
     * 判断注册启用。
     *
     * @return 是否成功
     */
    public boolean isRegistrationEnabled() {
        return registrationEnabled;
    }

    /**
     * 判断密码重置启用。
     *
     * @return 是否成功
     */
    public boolean isPasswordResetEnabled() {
        return passwordResetEnabled;
    }

    /**
     * 判断RememberMe启用。
     *
     * @return 是否成功
     */
    public boolean isRememberMeEnabled() {
        return rememberMeEnabled;
    }

    /**
     * 获取RememberMe最大AgeSeconds。
     *
     * @return 受影响行数
     */
    public int getRememberMeMaxAgeSeconds() {
        return rememberMeMaxAgeSeconds;
    }
}
