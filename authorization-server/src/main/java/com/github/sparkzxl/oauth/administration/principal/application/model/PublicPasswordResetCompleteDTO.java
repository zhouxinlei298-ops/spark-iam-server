package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 密码重置完成请求
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Getter
@Setter
@ApiModel(value = "PublicPasswordResetCompleteDTO", description = "密码重置完成请求")
public class PublicPasswordResetCompleteDTO extends StrictPublicRegistrationDTO {

    @ApiModelProperty("密码重置流程 ID")
    private String resetId;

    @ApiModelProperty("账号标识")
    private String identifier;

    @ApiModelProperty("验证码")
    private String verificationCode;

    @ApiModelProperty("新密码")
    private String password;
}
