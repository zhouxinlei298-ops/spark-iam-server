package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 客户端配置漂移变更行（旧值 → 新值）
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ClientConfigDriftChange", description = "客户端配置漂移变更行")
public class ClientConfigDriftChange implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("漂移类别")
    private ClientConfigDriftCategory category;

    @ApiModelProperty("租户id")
    private String tenantId;

    @ApiModelProperty("应用id")
    private String appId;

    @ApiModelProperty("字段")
    private String field;

    @ApiModelProperty("旧值")
    private String oldValue;

    @ApiModelProperty("新值")
    private String newValue;
}
