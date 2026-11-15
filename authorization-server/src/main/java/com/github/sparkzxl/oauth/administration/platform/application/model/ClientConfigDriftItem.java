package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 客户端配置漂移体检行
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ClientConfigDriftItem", description = "客户端配置漂移体检行")
public class ClientConfigDriftItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("漂移类别")
    private ClientConfigDriftCategory category;

    @ApiModelProperty("租户id；部署级体检项为空")
    private String tenantId;

    @ApiModelProperty("应用id；部署级体检项为空")
    private String appId;

    @ApiModelProperty("字段")
    private String field;

    @ApiModelProperty("当前值")
    private String currentValue;

    @ApiModelProperty("判定：OK / DRIFT / BLOCKED")
    private ClientConfigDriftVerdict verdict;

    @ApiModelProperty("建议目标值；不可自动修复时为空")
    private String targetValue;

    @ApiModelProperty("建议动作")
    private String suggestedAction;

    @ApiModelProperty("是否可自动修复")
    private boolean autoFixable;

    @ApiModelProperty("不可自动修复原因或判定依据")
    private String reason;
}
