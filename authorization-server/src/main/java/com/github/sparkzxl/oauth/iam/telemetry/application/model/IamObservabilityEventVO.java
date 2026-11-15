package com.github.sparkzxl.oauth.iam.telemetry.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * IAM统一可观测性事件VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-03 16:19:02
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "IamObservabilityEventVO", description = "IAM统一可观测性事件VO对象")
public class IamObservabilityEventVO implements Serializable {

    private static final long serialVersionUID = -7055878298225774671L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "事件幂等ID")
    private String eventId;

    @ApiModelProperty(value = "事件维度：AUTHORIZATION_SERVER | FLOW | IAM_RUNTIME")
    private String dimension;

    @ApiModelProperty(value = "事件维度展示名")
    private String dimensionName;

    @ApiModelProperty(value = "维度内稳定事件类型")
    private String eventType;

    @ApiModelProperty(value = "事件类型展示名")
    private String eventTypeName;

    @ApiModelProperty(value = "事件信封模式版本")
    private Integer schemaVersion;

    @ApiModelProperty(value = "事件结果")
    private String result;

    @ApiModelProperty(value = "事件结果展示名")
    private String resultName;

    @ApiModelProperty(value = "脱敏错误码")
    private String errorCode;

    @ApiModelProperty(value = "源事件发生时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime occurredAt;

    @ApiModelProperty(value = "事件入库时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime recordedAt;

    @ApiModelProperty(value = "当前请求关联ID")
    private String correlationId;

    @ApiModelProperty(value = "直接前因事件ID")
    private String causationId;

    @ApiModelProperty(value = "租户ID")
    private String tenantId;

    @ApiModelProperty(value = "应用ID")
    private String appId;

    @ApiModelProperty(value = "授权类型")
    private String grantType;

    @ApiModelProperty(value = "授权类型展示名")
    private String grantTypeName;

    @ApiModelProperty(value = "Flow逻辑键")
    private String flowKey;

    @ApiModelProperty(value = "Flow任务ID")
    private String taskId;

    @ApiModelProperty(value = "跨请求Flow执行关联ID，不是续办凭据")
    private String flowExecutionId;

    @ApiModelProperty(value = "客户端IP")
    private String clientIp;

    @ApiModelProperty(value = "已脱敏的扩展属性JSON文本")
    private String attributesJson;


}
