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
 * Flow事件outbox
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_platform_flow_event_outbox")
@ApiModel(value = "FlowEventOutbox对象", description = "Flow事件outbox")
public class FlowEventOutbox implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("事件类型")
    @TableField("event_type")
    private String eventType;

    @ApiModelProperty("聚合ID（如 flowKey 或 tenantId:flowType）")
    @TableField("aggregate_id")
    private String aggregateId;

    @ApiModelProperty("租户ID；平台事件为空")
    @TableField("tenant_id")
    private String tenantId;

    @ApiModelProperty("JSON 事件负载")
    @TableField("payload")
    private String payload;

    @ApiModelProperty("PENDING | PROCESSING | SENT | FAILED")
    @TableField("status")
    private String status;

    @ApiModelProperty("重试次数")
    @TableField("retry_count")
    private Integer retryCount;

    @ApiModelProperty("当前处理实例认领时间")
    @TableField("claimed_at")
    private LocalDateTime claimedAt;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField("sent_at")
    private LocalDateTime sentAt;
}
