package org.apollo.oauth.sharedkernel.messaging;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 短信模板类型枚举类
 *
 * @author zhouxinlei
 * @since 2023-11-30 10:45:57
 */
@Getter
@AllArgsConstructor
public enum SmsTemplateTypeEnum {

    LOGIN("SMS_217408224", "登录短信验证码", "【{}】您的短信验证码是{}，如非本人操作，请忽略该短信。"),
    REGISTER("SMS_217408224", "注册短信验证码", "【{}】您的短信验证码是{}，如非本人操作，请忽略该短信。"),
    FORGOT_PASSWORD("SMS_217408224", "忘记密码短信验证码", "【{}】您的短信验证码是{}，如非本人操作，请忽略该短信。"),
    CHANGE_PHONE("SMS_217408224", "更换绑定的手机号验证码", "【{}】您的短信验证码是{}，如非本人操作，请忽略该短信。"),
    WORK_ORDER_EXECUTE("SMS_217408224", "工单执行短信验证码", "【{}】您的短信验证码是{}，如非本人操作，请忽略该短信。"),
    ;

    private final String id;
    private final String desc;
    private final String template;

    public static SmsTemplateTypeEnum get(String name) {
        for (SmsTemplateTypeEnum codeTypeEnum : SmsTemplateTypeEnum.values()) {
            if (codeTypeEnum.name().equals(name)) {
                return codeTypeEnum;
            }
        }
        return null;
    }
}
