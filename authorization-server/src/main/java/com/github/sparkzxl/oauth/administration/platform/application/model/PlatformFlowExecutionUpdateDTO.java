package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * 平台Flow执行步骤更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "PlatformFlowExecutionUpdateDTO", description = "平台Flow执行步骤更新对象")
public class PlatformFlowExecutionUpdateDTO implements Serializable {


    private static final long serialVersionUID = 1L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "关联 sys_platform_flow_definition.id", example = "1")
    private Long flowDefinitionId;

    @ApiModelProperty(value = "FlowTask ID")
    private String taskId;

    @ApiModelProperty(value = "执行要求")
    private String requirement;

    @ApiModelProperty(value = "条件求值器ID")
    private String conditionEvaluatorId;

    @ApiModelProperty(value = "JSON 配置")
    private String config;


}
