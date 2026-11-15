package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * <p>
 * 恢复码状态响应。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Getter
@RequiredArgsConstructor
@ApiModel(value = "RecoveryCodeStatusVO", description = "恢复码状态响应")
public class RecoveryCodeStatusVO {

    @ApiModelProperty("剩余可用恢复码数量")
    private final int activeCount;
}
