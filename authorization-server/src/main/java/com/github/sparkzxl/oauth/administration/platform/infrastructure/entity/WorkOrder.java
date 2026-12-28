package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.github.sparkzxl.mybatis.enrich.EnrichField;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EnrichConstant;

/**
 * <p>
 * 工单
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-10
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_work_order")
@ApiModel(value = "WorkOrder对象", description = "工单")
public class WorkOrder implements Serializable {

    private static final long serialVersionUID = 3520411960746978498L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("工单编号")
    @TableField("order_no")
    private String orderNo;

    @ApiModelProperty("工单数据库")
    @TableField("order_data_base")
    private String orderDataBase;

    @ApiModelProperty("工单模板ID")
    @TableField("template_id")
    @EnrichField(ref = "templateName", loader = EnrichConstant.WORK_ORDER_TEMPLATE_BEAN_NAME)
    private Long templateId;

    @ApiModelProperty("工单模板名称")
    @TableField(exist = false)
    private String templateName;

    @ApiModelProperty(value = "工单模板字段(已弃用,使用order_params)")
    @TableField("template_field_id")
    @EnrichField(ref = "templateFieldName", loader = EnrichConstant.WORK_ORDER_TEMPLATE_FIELD_BEAN_NAME)
    private Long templateFieldId;

    @ApiModelProperty("工单模板字段名称")
    @TableField(exist = false)
    private String templateFieldName;

    @ApiModelProperty("工单字段(已弃用,使用order_params)")
    @TableField("order_field")
    private String orderField;

    @ApiModelProperty("工单字段值(已弃用,使用order_params)")
    @TableField("order_field_value")
    private String orderFieldValue;

    @ApiModelProperty("工单说明")
    @TableField("order_remark")
    private String orderRemark;

    @ApiModelProperty("工单SQL")
    @TableField("order_sql")
    private String orderSql;

    @ApiModelProperty("前置查询SQL（保存时解析后的）")
    @TableField("pre_query_sql")
    private String preQuerySql;

    @ApiModelProperty("工单参数(JSON结构化字段值集合)")
    @TableField("order_params")
    private String orderParams;

    @ApiModelProperty("操作类型: DELETE, UPDATE, INSERT")
    @TableField("operation_type")
    private String operationType;

    @ApiModelProperty("SQL模式: STRUCTURED, CUSTOM")
    @TableField("sql_mode")
    private String sqlMode;

    @ApiModelProperty("工单状态:0.待执行,1.执行成功,2.执行失败")
    @TableField("order_status")
    private Integer orderStatus;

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
