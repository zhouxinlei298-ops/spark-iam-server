package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * <p>
 * TOTP 绑定发起响应。
 * </p>
 * <p>
 * 只返回 otpauth URI，二维码由前端本地渲染；服务端不生成图片，也不返回 secret。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Getter
@RequiredArgsConstructor
@ApiModel(value = "TotpEnrollmentVO", description = "TOTP 绑定发起响应")
public class TotpEnrollmentVO {

    @ApiModelProperty("实例标识")
    private final String instanceId;
    @ApiModelProperty("otpauth URI，用于前端渲染二维码")
    private final String otpAuthUri;
}
