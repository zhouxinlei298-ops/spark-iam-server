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
 * 应用端点信息VO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ApplicationEndpointVO", description = "应用端点信息VO对象")
public class ApplicationEndpointVO implements Serializable {

    private static final long serialVersionUID = -240630720388150512L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "应用ID")
    private String appId;

    @ApiModelProperty(value = "登录页地址")
    private String loginUrl;

    @ApiModelProperty(value = "独立注册页地址")
    private String registerUrl;

    @ApiModelProperty(value = "忘记密码页地址")
    private String forgotPasswordUrl;

    @ApiModelProperty(value = "Consent 授权确认页地址")
    private String consentUrl;

    @ApiModelProperty(value = "MFA 验证页地址")
    private String mfaUrl;

    @ApiModelProperty(value = "TOTP 绑定页地址")
    private String mfaEnrollmentUrl;

    @ApiModelProperty(value = "授权URL")
    private String authorizationUrl;

    @ApiModelProperty(value = "用户信息端点")
    private String userinfoUrl;

    @ApiModelProperty(value = "服务发现地址")
    private String discoveryUrl;

    @ApiModelProperty(value = "Issuer地址")
    private String issuer;

    @ApiModelProperty(value = "登出端点")
    private String logoutUrl;

    @ApiModelProperty(value = "Token端点")
    private String tokenUrl;

    @ApiModelProperty(value = "JWKS 公钥端点")
    private String jwksUrl;

    @ApiModelProperty(value = "回收token端点")
    private String revokeTokenUrl;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

    @ApiModelProperty(value = "创建人id", example = "1")
    private Long createdBy;

    @ApiModelProperty(value = "创建时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "更新人id", example = "1")
    private Long updatedBy;

    @ApiModelProperty(value = "更新时间")
    @JsonDeserialize(using = LocalDateTimeDeserializer.class)
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updatedAt;

    @ApiModelProperty("租户id")
    private String tenantId;


}
