package com.github.sparkzxl.oauth.sharedkernel.mfa;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * MFA场景枚举
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Getter
@AllArgsConstructor
public enum MfaSceneEnum {

    LOGIN("login"),
    WORK_ORDER_EXECUTE("work_order_execute"),
    RESET_USER_TOTP("reset_user_totp"),
    SECURITY_CONFIG_UPDATE("security_config_update");

    private final String code;

    public static MfaSceneEnum getByCode(String code) {
        for (MfaSceneEnum sceneEnum : MfaSceneEnum.values()) {
            if (sceneEnum.getCode().equals(code)) {
                return sceneEnum;
            }
        }
        return null;
    }
}
