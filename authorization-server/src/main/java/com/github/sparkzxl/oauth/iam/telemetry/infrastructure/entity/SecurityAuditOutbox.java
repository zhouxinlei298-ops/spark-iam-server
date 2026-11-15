package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity;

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
 * 安全审计事务 Outbox。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_iam_audit_outbox")
@ApiModel(value = "SecurityAuditOutbox对象", description = "可靠安全审计Outbox")
public class SecurityAuditOutbox implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("事件幂等ID")
    @TableField("event_id")
    private String eventId;

    @ApiModelProperty("事件信封模式版本")
    @TableField("schema_version")
    private String schemaVersion;

    @ApiModelProperty("事件类型")
    @TableField("event_type")
    private String eventType;

    @ApiModelProperty("事件结果")
    @TableField("result")
    private String result;

    @ApiModelProperty("脱敏事件载荷JSON")
    @TableField("payload_json")
    private String payloadJson;

    @ApiModelProperty("PENDING | PROCESSING | RETRY | SENT | DEAD_LETTER")
    @TableField("status")
    private String status;

    @ApiModelProperty("已尝试投递次数")
    @TableField("retry_count")
    private Integer retryCount;

    @ApiModelProperty("下次投递时间")
    @TableField("next_attempt_at")
    private LocalDateTime nextAttemptAt;

    @ApiModelProperty("当前认领时间")
    @TableField("claimed_at")
    private LocalDateTime claimedAt;

    @ApiModelProperty("投递完成时间")
    @TableField("sent_at")
    private LocalDateTime sentAt;

    @ApiModelProperty("死信时间")
    @TableField("dead_lettered_at")
    private LocalDateTime deadLetteredAt;

    @ApiModelProperty("最近一次脱敏错误码")
    @TableField("last_error_code")
    private String lastErrorCode;

    @ApiModelProperty("事件入Outbox时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
