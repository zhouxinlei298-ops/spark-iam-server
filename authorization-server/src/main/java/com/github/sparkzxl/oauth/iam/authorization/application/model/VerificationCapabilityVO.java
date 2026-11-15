package com.github.sparkzxl.oauth.iam.authorization.application.model;

import java.io.Serializable;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * <p>
 * 当前主体可用的附加验证方式响应。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Data
@Accessors(chain = true)
public class VerificationCapabilityVO implements Serializable {

    private static final long serialVersionUID = 4471203915057621154L;

    /**
     * 可用方式编码（TOTP / SMS_OTP / RECOVERY_CODE / WEBAUTHN），顺序稳定。
     */
    private List<String> methods;
}
