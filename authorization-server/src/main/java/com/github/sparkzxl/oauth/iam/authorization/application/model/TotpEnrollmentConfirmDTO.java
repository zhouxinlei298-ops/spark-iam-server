package com.github.sparkzxl.oauth.iam.authorization.application.model;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * TOTP 绑定确认请求。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Getter
@Setter
public class TotpEnrollmentConfirmDTO {

    @NotBlank(message = "动态码不能为空")
    @Pattern(regexp = "[0-9]{6}", message = "动态码格式不正确")
    private String code;
}
