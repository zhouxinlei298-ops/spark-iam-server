package com.github.sparkzxl.oauth.iam.authorization.application.model;

import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 授权TOTP登记展示对象。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
public class AuthorizationTotpEnrollmentVO implements Serializable {

    private static final long serialVersionUID = 8251370897263943400L;

    private String otpAuthUri;
    private Long expiresIn;
}
