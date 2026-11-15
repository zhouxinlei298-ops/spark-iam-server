package com.github.sparkzxl.oauth.administration.authentication.application.model;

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
 * 认证尝试记录VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ClientAuthAttemptVO", description = "认证尝试记录VO对象")
public class ClientAuthAttemptVO implements Serializable {


    private static final long serialVersionUID = 1L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "租户ID")
    private String tenantId;

    @ApiModelProperty(value = "应用ID")
    private String appId;

    /**
     * 审计关联标识；客户端认证记录为客户端ID，资源拥有者凭据认证记录为用户名不可逆摘要。
     */
    @ApiModelProperty(value = "标识值（用户名为不可逆摘要）")
    private String identifier;

    @ApiModelProperty(value = "标识类型编码 CLIENT_ID/USERNAME_HASH/IP")
    private String identifierType;

    @ApiModelProperty(value = "尝试类型编码 CLIENT_AUTH/RESOURCE_OWNER_CREDENTIAL")
    private String attemptType;

    @ApiModelProperty(value = "是否成功", example = "1")
    private Boolean success;

    @ApiModelProperty(value = "发生时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime occurredAt;

}
