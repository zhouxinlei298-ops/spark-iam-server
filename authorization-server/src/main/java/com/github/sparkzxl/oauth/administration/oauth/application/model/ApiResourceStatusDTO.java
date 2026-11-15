package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 资源目录启停参数。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
@Setter
@ApiModel(value = "ApiResourceStatusDTO对象", description = "资源目录启停参数")
public class ApiResourceStatusDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "资源 URI", required = true)
    private String resourceIndicator;

    @ApiModelProperty(value = "目标状态", required = true)
    private Boolean enabled;

    @ApiModelProperty("期望版本；为空表示不做版本校验")
    private Long expectedVersion;
}
