package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.authentication.AuthenticationMethod;
import java.util.ArrayList;
import java.util.List;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;
import com.github.sparkzxl.oauth.iam.authorization.application.model.LoginInteractionVO;

/**
 * 应用登录交互策略解析器。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public class ApplicationLoginInteractionPolicyResolver {

    /**
     * 解析登录交互展示模型。
     *
     * @param policy 租户登录策略快照
     * @return 登录交互展示模型
     * @throws IllegalArgumentException 策略为空时抛出
     */
    public LoginInteractionVO resolve(LoginPolicySnapshot policy) {
        if (policy == null) {
            throw new IllegalArgumentException("login policy snapshot is required");
        }
        return new LoginInteractionVO()
                .setAppId(policy.getApplicationId().getValue())
                .setTenantSlug(policy.getTenantId().getValue())
                .setAppName(policy.getApplicationName())
                .setIcon(policy.getIcon())
                .setAppType(policy.getApplicationType())
                .setEnabledLoginMethods(policy.getEnabledLoginMethods())
                .setRegistrationEnabled(policy.isRegistrationEnabled())
                .setPasswordResetEnabled(policy.isPasswordResetEnabled())
                .setRememberMeEnabled(policy.isRememberMeEnabled())
                .setRememberMeMaxAgeSeconds(policy.getRememberMeMaxAgeSeconds())
                .setAuthenticationMethods(authenticationMethods(policy.getEnabledLoginMethods()))
                .setExpectedAction(LoginInteractionVO.ACTION_AUTHENTICATE);
    }

    /**
     * 将租户登录策略中的登录方式映射为服务端允许的主体认证方法。
     *
     * @param enabledLoginMethods 逗号分隔的登录方式
     * @return 主体认证方法编码列表，保持策略顺序
     */
    private static List<String> authenticationMethods(String enabledLoginMethods) {
        List<String> methods = new ArrayList<>();
        for (TenantLoginMethod method : TenantLoginMethod.parseCsv(enabledLoginMethods)) {
            if (method == TenantLoginMethod.PASSWORD) {
                methods.add(AuthenticationMethod.PASSWORD.value());
            } else if (method == TenantLoginMethod.PASSKEY) {
                methods.add(AuthenticationMethod.PASSKEY.value());
            } else if (method == TenantLoginMethod.SOCIAL) {
                methods.add(AuthenticationMethod.SOCIAL.value());
            }
        }
        return methods;
    }

    /**
     * 判断主体认证方法是否被租户登录策略启用。
     *
     * <p>与登录页展示的 {@code authenticationMethods} 共用同一份映射，避免交互服务再按方法名特判。</p>
     *
     * @param enabledLoginMethods 逗号分隔的登录方式
     * @param method              主体认证方法
     * @return 策略启用该方法时返回 {@code true}
     */
    public static boolean authenticationMethodEnabled(String enabledLoginMethods, AuthenticationMethod method) {
        return method != null && authenticationMethods(enabledLoginMethods).contains(method.value());
    }
}
