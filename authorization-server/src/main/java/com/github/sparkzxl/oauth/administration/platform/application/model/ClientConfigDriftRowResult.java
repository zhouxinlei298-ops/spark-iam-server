package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 客户端配置漂移执行结果行
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ClientConfigDriftRowResult", description = "客户端配置漂移执行结果行")
public class ClientConfigDriftRowResult implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("漂移类别")
    private ClientConfigDriftCategory category;

    @ApiModelProperty("租户id")
    private String tenantId;

    @ApiModelProperty("应用id")
    private String appId;

    @ApiModelProperty("字段")
    private String field;

    @ApiModelProperty("新值")
    private String newValue;

    @ApiModelProperty("是否执行成功")
    private boolean success;

    @ApiModelProperty("失败原因；成功时为空")
    private String message;
}
