package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 工单模板
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-10 14:48:20
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_work_order_template_field")
@ApiModel(value = "WorkOrderTemplateField对象", description = "工单模板")
public class WorkOrderTemplateField implements Serializable {

    private static final long serialVersionUID = -4150364872642848212L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("工单模板ID")
    @TableField("template_id")
    private Long templateId;

    @ApiModelProperty("字段key")
    @TableField("field_code")
    private String fieldCode;

    @ApiModelProperty("字段名称")
    @TableField("field_name")
    private String fieldName;

    @ApiModelProperty("字段角色: WHERE-条件, SET-更新值, COLUMN-插入列")
    @TableField("field_role")
    private String fieldRole;

    @ApiModelProperty("字段值类型: STRING, NUMBER, DATE")
    @TableField("field_value_type")
    private String fieldValueType;

    @ApiModelProperty("条件模板: 如 project_code IN ({values})、status = {value}")
    @TableField("condition_template")
    private String conditionTemplate;

    @ApiModelProperty("排序序号")
    @TableField("sort_order")
    private Integer sortOrder;

    @ApiModelProperty("默认值")
    @TableField("default_value")
    private String defaultValue;

    @ApiModelProperty("是否必填")
    @TableField("is_required")
    private Boolean isRequired;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
