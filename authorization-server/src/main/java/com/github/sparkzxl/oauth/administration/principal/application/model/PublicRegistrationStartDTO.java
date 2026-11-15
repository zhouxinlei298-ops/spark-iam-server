package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 独立注册启动请求
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Getter
@Setter
@ApiModel(value = "PublicRegistrationStartDTO", description = "独立注册启动请求")
public class PublicRegistrationStartDTO extends StrictPublicRegistrationDTO {

    @ApiModelProperty("注册验证方式")
    private String method;
}
