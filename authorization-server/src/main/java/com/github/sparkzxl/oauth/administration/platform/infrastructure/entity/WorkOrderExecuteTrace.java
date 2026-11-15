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
 * 工单SQL执行轨迹
 *
 * @author zhouxinlei
 * @since 2025-05-07
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_work_order_execute_trace")
@ApiModel(value = "WorkOrderExecuteTrace对象", description = "工单SQL执行轨迹")
public class WorkOrderExecuteTrace implements Serializable {

    private static final long serialVersionUID = 8520411960746978499L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("工单ID")
    @TableField("work_order_id")
    private Long workOrderId;

    @ApiModelProperty("工单编号")
    @TableField("work_order_no")
    private String workOrderNo;

    @ApiModelProperty("执行的目标数据库编码")
    @TableField("order_data_base")
    private String orderDataBase;

    @ApiModelProperty("执行的SQL内容")
    @TableField("order_sql")
    private String orderSql;

    @ApiModelProperty("执行人姓名")
    @TableField("executor_name")
    private String executorName;

    @ApiModelProperty("执行人手机号")
    @TableField("executor_phone")
    private String executorPhone;

    @ApiModelProperty("执行状态:0执行中,1成功,2失败")
    @TableField("execute_status")
    private Integer executeStatus;

    @ApiModelProperty("执行耗时(毫秒)")
    @TableField("execute_duration")
    private Long executeDuration;

    @ApiModelProperty("失败原因")
    @TableField("error_message")
    private String errorMessage;

    @ApiModelProperty("执行时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

}
