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
 * IAM统一可观测性事件
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_iam_event")
@ApiModel(value = "IamObservabilityEvent对象", description = "IAM统一可观测性事件")
public class IamObservabilityEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("事件幂等ID")
    @TableField("event_id")
    private String eventId;

    @ApiModelProperty("事件维度：AUTHORIZATION_SERVER | FLOW | IAM_RUNTIME")
    @TableField("dimension")
    private String dimension;

    @ApiModelProperty("维度内稳定事件类型")
    @TableField("event_type")
    private String eventType;

    @ApiModelProperty("事件信封模式版本")
    @TableField("schema_version")
    private Integer schemaVersion;

    @ApiModelProperty("事件结果")
    @TableField("result")
    private String result;

    @ApiModelProperty("脱敏错误码")
    @TableField("error_code")
    private String errorCode;

    @ApiModelProperty("源事件发生时间")
    @TableField("occurred_at")
    private LocalDateTime occurredAt;

    @ApiModelProperty("事件入库时间")
    @TableField("recorded_at")
    private LocalDateTime recordedAt;

    @ApiModelProperty("当前请求关联ID")
    @TableField("correlation_id")
    private String correlationId;

    @ApiModelProperty("直接前因事件ID")
    @TableField("causation_id")
    private String causationId;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("应用ID")
    @TableField("app_id")
    private String appId;

    @ApiModelProperty("授权类型")
    @TableField("grant_type")
    private String grantType;

    @ApiModelProperty("Flow逻辑键")
    @TableField("flow_key")
    private String flowKey;

    @ApiModelProperty("Flow任务ID")
    @TableField("task_id")
    private String taskId;

    @ApiModelProperty("跨请求Flow执行关联ID，不是续办凭据")
    @TableField("flow_execution_id")
    private String flowExecutionId;

    @ApiModelProperty("客户端IP")
    @TableField("client_ip")
    private String clientIp;

    @ApiModelProperty("已脱敏的扩展属性JSON文本")
    @TableField("attributes_json")
    private String attributesJson;
}
