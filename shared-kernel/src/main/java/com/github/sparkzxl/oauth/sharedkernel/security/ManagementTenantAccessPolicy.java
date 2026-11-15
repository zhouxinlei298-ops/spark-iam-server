package com.github.sparkzxl.oauth.sharedkernel.security;

import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;

/**
 * 管理端切换租户与平台级管理入口共用的主体准入策略。
 *
 * <p>判定只使用登录时冻结的管理端注册应用、认证主体原租户和用户类型；工作租户由调用方 单独维护，不能改变平台管理准入结果。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public final class ManagementTenantAccessPolicy {

    /**
     * 按切换租户同类顺序返回第一个拒绝原因。
     *
     * @param registrationId 登录时冻结的管理端注册应用
     * @param actorTenantId  认证主体原租户
     * @param userType       认证主体用户类型
     * @return 拒绝原因；null表示允许
     */
    public static DenialReason denialReason(
            String registrationId, String actorTenantId, Object userType) {
        if (!OauthConstant.APP_ID_MASTER.equals(registrationId)) {
            return DenialReason.NON_MANAGEMENT_REGISTRATION;
        }
        if (!OauthConstant.APP_ID_MASTER.equals(actorTenantId)) {
            return DenialReason.ACTOR_OUTSIDE_MASTER_TENANT;
        }
        if (!OauthConstant.APP_ID_MASTER.equals(userType)) {
            return DenialReason.ACTOR_NOT_MASTER_USER_TYPE;
        }
        return null;
    }

    /**
     * 平台管理准入拒绝原因。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    public enum DenialReason {
        NON_MANAGEMENT_REGISTRATION,
        ACTOR_OUTSIDE_MASTER_TENANT,
        ACTOR_NOT_MASTER_USER_TYPE
    }

    private ManagementTenantAccessPolicy() {
    }
}
