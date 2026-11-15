package com.github.sparkzxl.oauth.administration.platform.application.model;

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
 * Flow解析审计VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 17:37:38
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "FlowResolutionAuditVO", description = "Flow解析审计VO对象")
public class FlowResolutionAuditVO implements Serializable {


    private static final long serialVersionUID = 1L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "租户ID")
    private String tenantId;

    @ApiModelProperty(value = "客户端ID")
    private String clientId;

    @ApiModelProperty(value = "Flow 类型")
    private String flowType;

    @ApiModelProperty(value = "Flow来源")
    private String source;

    @ApiModelProperty(value = "来源展示名称")
    private String sourceName;

    @ApiModelProperty(value = "Flow定义key")
    private String flowKey;

    @ApiModelProperty(value = "解析到的 Flow 展示名称")
    private String flowName;

    @ApiModelProperty(value = "Flow版本", example = "1")
    private Integer version;

    @ApiModelProperty(value = "审计结果")
    private String result;

    @ApiModelProperty(value = "解析结果展示名称")
    private String resultName;

    @ApiModelProperty(value = "降级原因或错误描述")
    private String reason;

    @ApiModelProperty(value = "请求追踪ID")
    private String requestId;

    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;


}
