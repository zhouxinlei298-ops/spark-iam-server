package com.github.sparkzxl.oauth.bff.domain.policy;

/**
 * BFF租户切换Denial原因。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
public enum BffTenantSwitchDenialReason {

    NON_MANAGEMENT_REGISTRATION("non_management_registration"),
    ACTOR_OUTSIDE_MASTER_TENANT("actor_outside_master_tenant"),
    ACTOR_NOT_MASTER_USER_TYPE("actor_not_master_user_type");

    private final String code;

    BffTenantSwitchDenialReason(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
