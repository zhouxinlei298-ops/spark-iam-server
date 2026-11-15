package com.github.sparkzxl.oauth.protection.infrastructure.entity;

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
 * 受保护字段批量治理任务
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-13 16:59:10
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_protected_field_bulk_task")
@ApiModel(value = "ProtectedFieldBulkTask对象", description = "受保护字段批量治理任务")
public class ProtectedFieldBulkTask implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("任务ID")
    @TableField("task_id")
    private String taskId;

    @ApiModelProperty("操作类型：ENCRYPT、DECRYPT")
    @TableField("operation_type")
    private String operationType;

    @ApiModelProperty("治理范围类型")
    @TableField("scope_type")
    private String scopeType;

    @ApiModelProperty("治理范围标识")
    @TableField("scope_id")
    private String scopeId;

    @ApiModelProperty("活动任务互斥键，终态为NULL")
    @TableField("active_scope_key")
    private String activeScopeKey;

    @ApiModelProperty("任务状态")
    @TableField("status")
    private String status;

    @ApiModelProperty("执行实例")
    @TableField("owner_instance")
    private String ownerInstance;

    @ApiModelProperty("租约令牌")
    @TableField("lock_token")
    private String lockToken;

    @ApiModelProperty("租约到期时间")
    @TableField("lease_until")
    private LocalDateTime leaseUntil;

    @ApiModelProperty("操作者标识")
    @TableField("operator_id")
    private String operatorId;

    @ApiModelProperty("操作原因码")
    @TableField("reason_code")
    private String reasonCode;

    @ApiModelProperty("总数")
    @TableField("total_count")
    private Long totalCount;

    @ApiModelProperty("成功数")
    @TableField("success_count")
    private Long successCount;

    @ApiModelProperty("失败数")
    @TableField("failure_count")
    private Long failureCount;

    @ApiModelProperty("隔离数")
    @TableField("isolation_count")
    private Long isolationCount;

    @ApiModelProperty("开始时间")
    @TableField("started_at")
    private LocalDateTime startedAt;

    @ApiModelProperty("结束时间")
    @TableField("finished_at")
    private LocalDateTime finishedAt;

    @ApiModelProperty("乐观锁版本")
    @TableField("version")
    private Integer version;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
