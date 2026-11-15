package com.github.sparkzxl.oauth.sharedkernel.mfa;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * MFA类型枚举
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Getter
@AllArgsConstructor
public enum MfaTypeEnum {

    SMS("sms"),
    TOTP("totp"),
    EMAIL("email");

    private final String code;

    public static MfaTypeEnum getByCode(String code) {
        for (MfaTypeEnum typeEnum : MfaTypeEnum.values()) {
            if (typeEnum.getCode().equals(code)) {
                return typeEnum;
            }
        }
        return null;
    }
}
