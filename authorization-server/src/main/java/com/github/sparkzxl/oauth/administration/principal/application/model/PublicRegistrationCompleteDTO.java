package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 独立注册完成请求
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Getter
@Setter
@ApiModel(value = "PublicRegistrationCompleteDTO", description = "独立注册完成请求")
public class PublicRegistrationCompleteDTO extends StrictPublicRegistrationDTO {

    @ApiModelProperty("注册流程 ID")
    private String registrationId;

    @ApiModelProperty("账号标识")
    private String identifier;

    @ApiModelProperty("验证码")
    private String verificationCode;

    @ApiModelProperty("初始密码")
    private String password;

    @ApiModelProperty("服务条款版本")
    private String termsVersion;

    @ApiModelProperty("是否接受服务条款")
    private String termsAccepted;

}
