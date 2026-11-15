package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 平台Flow执行步骤
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_platform_flow_execution")
@ApiModel(value = "PlatformFlowExecution对象", description = "平台Flow执行步骤")
public class PlatformFlowExecution implements Serializable {

    private static final long serialVersionUID = 2895964792891460114L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("关联 sys_platform_flow_definition.id")
    @TableField("flow_definition_id")
    private Long flowDefinitionId;

    @ApiModelProperty("FlowTask ID")
    @TableField("task_id")
    private String taskId;

    @ApiModelProperty("跨草稿重写保持稳定的执行键")
    @TableField("flow_node_key")
    private String flowNodeKey;

    @ApiModelProperty("执行要求")
    @TableField("requirement")
    private String requirement;

    @ApiModelProperty("条件求值器ID")
    @TableField("condition_evaluator_id")
    private String conditionEvaluatorId;

    @ApiModelProperty("JSON 配置")
    @TableField("config")
    private String config;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
