package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/** 应用内省范围登记参数；两标志必须显式提交。 */
@Data
@ApiModel("ApplicationIntrospectionScopeSaveDTO对象")
public class ApplicationIntrospectionScopeSaveDTO {
    @ApiModelProperty("应用标识")
    private String appId;
    @ApiModelProperty("是否为受信内省调用方")
    private Boolean introspectionCallerTrusted;
    @ApiModelProperty("是否允许受信方内省本应用令牌")
    private Boolean introspectionExposable;
    @ApiModelProperty("期望的协议档案版本")
    private Long expectedVersion;
}
