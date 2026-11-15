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
 * @since 2025-05-29
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_work_order_template")
@ApiModel(value = "WorkOrderTemplate对象", description = "工单模板")
public class WorkOrderTemplate implements Serializable {

    private static final long serialVersionUID = 4798762956630439404L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("模板编码")
    @TableField("code")
    private String code;

    @ApiModelProperty("模板名称")
    @TableField("name")
    private String name;

    @ApiModelProperty("模板内容")
    @TableField("content")
    private String content;

    @ApiModelProperty("操作类型: DELETE, UPDATE, INSERT")
    @TableField("operation_type")
    private String operationType;

    @ApiModelProperty("目标表名（结构化模式使用）")
    @TableField("table_name")
    private String tableName;

    @ApiModelProperty("SQL模式: STRUCTURED-结构化生成, CUSTOM-自定义模板")
    @TableField("sql_mode")
    private String sqlMode;

    @ApiModelProperty("前置查询SQL模板（可选），仅CUSTOM模式使用")
    @TableField("pre_query_sql")
    private String preQuerySql;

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
