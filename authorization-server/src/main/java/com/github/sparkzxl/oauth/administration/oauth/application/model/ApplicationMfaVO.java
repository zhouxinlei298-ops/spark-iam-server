package com.github.sparkzxl.oauth.administration.oauth.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.*;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 应用多因素认证配置VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ApplicationMfaVO", description = "应用多因素认证配置VO对象")
public class ApplicationMfaVO implements Serializable {

    private static final long serialVersionUID = 7951806912891375388L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "租户id")
    private String tenantId;

    @ApiModelProperty(value = "应用ID")
    private String appId;

    @ApiModelProperty(value = "MFA场景")
    private String scene;

    @ApiModelProperty(value = "触发模式 ALWAYS/ON_SENSITIVE/ON_HIGH_ACR")
    private String triggerMode;

    @ApiModelProperty(value = "触发scope，逗号分隔")
    private String triggerScopes;

    @ApiModelProperty(value = "通道优先级，逗号分隔 如 totp,sms,email")
    private String channelPriority;

    @ApiModelProperty(value = "目标ACR")
    private String targetAcr;

    @ApiModelProperty(value = "是否记住设备(0:否,1:是)")
    private Boolean rememberDevice;

    @ApiModelProperty(value = "记住设备时长(秒)")
    private Integer rememberTtl;

    @ApiModelProperty(value = "是否启用(0:禁用,1:启用)")
    private Boolean enabled;

    @ApiModelProperty(value = "创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "创建人id", example = "1")
    private Long createdBy;

    @ApiModelProperty(value = "更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;

    @ApiModelProperty(value = "更新人id", example = "1")
    private Long updatedBy;


}
