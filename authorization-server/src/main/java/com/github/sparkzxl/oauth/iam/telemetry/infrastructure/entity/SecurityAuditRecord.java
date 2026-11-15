package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity;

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
 * 已可靠投递的安全审计记录。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_iam_audit_record")
@ApiModel(value = "SecurityAuditRecord对象", description = "可靠安全审计记录")
public class SecurityAuditRecord implements Serializable {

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

    @ApiModelProperty("源事件发生时间")
    @TableField("occurred_at")
    private LocalDateTime occurredAt;

    @ApiModelProperty("审计记录持久化时间")
    @TableField("recorded_at")
    private LocalDateTime recordedAt;

    @ApiModelProperty("租户领域隔离标识")
    @TableField("tenant_id")
    private String tenantId;

    @ApiModelProperty("已验证客户端引用")
    @TableField("client_id")
    private String clientId;

    @ApiModelProperty("脱敏主体引用")
    @TableField("actor_ref")
    private String actorRef;

    @ApiModelProperty("当前请求关联ID")
    @TableField("correlation_id")
    private String correlationId;

    @ApiModelProperty("直接前因事件ID")
    @TableField("causation_id")
    private String causationId;

    @ApiModelProperty("脱敏扩展属性JSON")
    @TableField("attributes_json")
    private String attributesJson;
}
