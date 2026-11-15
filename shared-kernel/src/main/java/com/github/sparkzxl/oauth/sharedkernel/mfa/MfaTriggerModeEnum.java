package com.github.sparkzxl.oauth.sharedkernel.mfa;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * MFA 触发模式（三维模型）
 *
 * <p>ALWAYS —— 总是触发 MFA；ON_SENSITIVE —— 命中高敏 scope 时 step-up；
 * ON_HIGH_ACR —— 请求 acr_values 达到或超过目标 ACR 时触发。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Getter
@AllArgsConstructor
public enum MfaTriggerModeEnum {

    ALWAYS("always"),
    ON_SENSITIVE("on_sensitive"),
    ON_HIGH_ACR("on_high_acr");

    private final String code;

    public static MfaTriggerModeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (MfaTriggerModeEnum modeEnum : values()) {
            if (modeEnum.getCode().equalsIgnoreCase(code.trim())) {
                return modeEnum;
            }
        }
        return null;
    }
}
