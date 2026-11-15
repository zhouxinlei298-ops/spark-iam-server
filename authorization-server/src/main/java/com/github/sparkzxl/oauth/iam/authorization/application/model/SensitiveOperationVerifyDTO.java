package com.github.sparkzxl.oauth.iam.authorization.application.model;

import javax.validation.constraints.Size;
import lombok.Data;

/**
 * 敏感操作步进验证请求。
 *
 * <p>051 评审修复：code 的 6 位校验从 Bean Validation 移至服务层按方法判定——
 * WEBAUTHN 验证以 webauthnAssertion 替代 code，此处不能无条件强校验 6 位码
 * （否则 Passkey 验证请求在进服务前即被 400 拒绝）。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Data
public class SensitiveOperationVerifyDTO {

    /**
     * 六位验证码；method=WEBAUTHN 时不要求。
     */
    @Size(max = 8, message = "验证码格式不正确")
    private String code;

    /**
     * 验证方法（TOTP / SMS_OTP / WEBAUTHN）；可空时使用挑战默认方法。
     */
    @Size(max = 16, message = "验证方法不正确")
    private String method;

    /**
     * WebAuthn 断言 JSON（method=WEBAUTHN 时必填，替代 code）。
     */
    @Size(max = 65536, message = "WebAuthn 断言超出允许长度")
    private String webauthnAssertion;
}
