package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 独立注册验证码请求
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Getter
@Setter
@ApiModel(value = "PublicRegistrationCodeDTO", description = "独立注册验证码请求")
public class PublicRegistrationCodeDTO extends StrictPublicRegistrationDTO {

    @ApiModelProperty("注册流程 ID")
    private String registrationId;

    @ApiModelProperty("账号标识")
    private String identifier;

    @ApiModelProperty("供应商挑战响应，仅用于服务端验证")
    private String challengeResponse;

}
