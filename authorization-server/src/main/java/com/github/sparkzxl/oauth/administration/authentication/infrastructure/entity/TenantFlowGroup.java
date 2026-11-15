package com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity;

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
 * 租户 Flow 组定义（与平台共用同一组模型）。
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-09-13
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_flow_group")
@ApiModel(value = "TenantFlowGroup对象", description = "租户 Flow 组定义")
public class TenantFlowGroup implements Serializable {

    private static final long serialVersionUID = 4152703881945127710L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("关联 tenant_flow_definition.id")
    @TableField("flow_definition_id")
    private Long flowDefinitionId;

    @ApiModelProperty("租户ID")
    @TableField("tenant_id")
    private String tenantId;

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
