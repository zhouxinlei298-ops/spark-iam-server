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
 * 平台 Flow 组定义（显式 FlowGroup/SUBFLOW）。
 * </p>
 *
 * <p>成员以有序执行键列表存储，与核心 {@code FlowGroup#memberFlowNodeKeys} 一一对应；
 * 组级条件只挂在组上，成员执行行不承载任务级条件。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-13
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_platform_flow_group")
@ApiModel(value = "PlatformFlowGroup对象", description = "平台 Flow 组定义")
public class PlatformFlowGroup implements Serializable {

    private static final long serialVersionUID = 6159348731204517792L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("关联 sys_platform_flow_definition.id")
    @TableField("flow_definition_id")
    private Long flowDefinitionId;

    @ApiModelProperty("组稳定键")
    @TableField("group_key")
    private String groupKey;

    @ApiModelProperty("组类型：GROUP/SUBFLOW")
    @TableField("group_type")
    private String groupType;

    @ApiModelProperty("组级执行要求：REQUIRED/ALTERNATIVE/CONDITIONAL")
    @TableField("requirement")
    private String requirement;

    @ApiModelProperty("组级条件评估器ID")
    @TableField("condition_evaluator_id")
    private String conditionEvaluatorId;

    @ApiModelProperty("父组键（第一期为空）")
    @TableField("parent_group_key")
    private String parentGroupKey;

    @ApiModelProperty("有序成员执行键，逗号分隔")
    @TableField("member_flow_node_keys")
    private String memberFlowNodeKeys;

    @ApiModelProperty("组展示顺序")
    @TableField("sort_no")
    private Integer sortNo;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
