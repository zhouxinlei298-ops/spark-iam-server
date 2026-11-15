package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * <p>
 * 短信手机号绑定发起响应。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Getter
@RequiredArgsConstructor
@ApiModel(value = "SmsEnrollmentVO", description = "短信手机号绑定发起响应")
public class SmsEnrollmentVO {

    @ApiModelProperty("实例标识")
    private final String instanceId;
    @ApiModelProperty("脱敏手机号")
    private final String targetMasked;
}
