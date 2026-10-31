package org.apollo.oauth.iam.authorization.application.model;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import lombok.Data;

/**
 * 敏感操作步进验证请求。
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Data
public class SensitiveOperationVerifyDTO {

    /**
     * 六位验证码。
     */
    @NotBlank(message = "验证码不能为空")
    @Pattern(regexp = "[0-9]{6}", message = "验证码格式不正确")
    private String code;

    /**
     * 验证方法（TOTP / SMS_OTP / WEBAUTHN）；可空时使用挑战默认方法。
     */
    private String method;

    /**
     * WebAuthn 断言 JSON（method=WEBAUTHN 时必填，替代 code）。
     */
    private String webauthnAssertion;
}
