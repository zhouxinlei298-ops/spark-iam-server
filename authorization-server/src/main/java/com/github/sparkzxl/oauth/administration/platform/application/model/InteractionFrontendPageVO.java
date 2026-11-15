package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 交互页类型与前端路径只读视图。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "InteractionFrontendPageVO", description = "交互页类型与前端路径")
public class InteractionFrontendPageVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("交互页类型")
    private String type;

    @ApiModelProperty("租户段之后的前端页面路径")
    private String path;
}
