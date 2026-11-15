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
 * 受保护字段批量任务字段进度
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-13 16:59:10
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_protected_field_bulk_task_field")
@ApiModel(value = "ProtectedFieldBulkTaskField对象", description = "受保护字段批量任务字段进度")
public class ProtectedFieldBulkTaskField implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("任务ID")
    @TableField("task_id")
    private String taskId;

    @ApiModelProperty("主体类型")
    @TableField("owner_type")
    private String ownerType;

    @ApiModelProperty("受保护字段编码")
    @TableField("field_code")
    private String fieldCode;

    @ApiModelProperty("数据状态")
    @TableField("data_state")
    private String dataState;

    @ApiModelProperty("总数")
    @TableField("total_count")
    private Long totalCount;

    @ApiModelProperty("已处理数")
    @TableField("processed_count")
    private Long processedCount;

    @ApiModelProperty("成功数")
    @TableField("success_count")
    private Long successCount;

    @ApiModelProperty("失败数")
    @TableField("failure_count")
    private Long failureCount;

    @ApiModelProperty("隔离数")
    @TableField("isolation_count")
    private Long isolationCount;

    @ApiModelProperty("最近失败原因码")
    @TableField("failure_reason_code")
    private String failureReasonCode;

    @ApiModelProperty("批次游标记录ID")
    @TableField("cursor_record_id")
    private Long cursorRecordId;

    @ApiModelProperty("当前批次令牌")
    @TableField("batch_token")
    private String batchToken;

    @ApiModelProperty("字段是否完成")
    @TableField("completed")
    private Boolean completed;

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
