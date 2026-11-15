package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 密码重置启动请求
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Getter
@Setter
@ApiModel(value = "PublicPasswordResetStartDTO", description = "密码重置启动请求")
public class PublicPasswordResetStartDTO extends StrictPublicRegistrationDTO {

    @ApiModelProperty("账号标识")
    private String identifier;
}
