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
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * <p>
 * 应用客户端配置VO对象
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
@ApiModel(value = "ApplicationClientVO", description = "应用客户端配置VO对象")
public class ApplicationClientVO implements Serializable {

    private static final long serialVersionUID = 2882100811372389949L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "租户id")
    private String tenantId;

    @ApiModelProperty(value = "应用ID")
    private String appId;

    @ApiModelProperty("协议类型")
    private String protocol;

    @ApiModelProperty("协议类型名称")
    private String protocolName;

    @ApiModelProperty(value = "授权后重定向的URI")
    private String redirectUri;

    @ApiModelProperty(value = "成功注销后回调url")
    private String logoutRedirectUri;

    @ApiModelProperty(value = "应用程序的状态，当它为false时，不允许登录")
    private Boolean available;

    @ApiModelProperty(value = "应用描述")
    private String description;

    @ApiModelProperty(value = "授予应用程序的权限范围，用空格分隔，例如:' openid email phone '")
    private String scopes;

    @ApiModelProperty(value = "授予应用程序的权限范围集合")
    private List<String> scopeList;

    @ApiModelProperty(value = "授予应用程序的授权类型，用空格分隔")
    private String grantTypes;

    @ApiModelProperty(value = "授权类型集合")
    private List<String> grantTypeList;

    @ApiModelProperty(value = "应用程序授予的响应类型字典")
    private String responseTypeCode;

    @ApiModelProperty(value = "应用程序授予的响应类型字典列表")
    private List<String> responseTypeCodeList;

    @ApiModelProperty(value = "应用程序授予的响应类型，用空格分隔，例如：code,token,id_token,id_token_token,code_id_token,code_token,code_id_token_token")
    private String responseTypes;

    @ApiModelProperty(value = "响应类型集合")
    private List<String> responseTypeList;

    @ApiModelProperty(value = "当autoApprove为true时，将自动批准授权(不显示确认授权的页面)。")
    private Boolean autoApprove;

    @ApiModelProperty(value = "是否开启PKCE模式（0.不开启，1.开启）")
    private Boolean enablePkce;

    @ApiModelProperty(value = "PKCE挑战码的加密方法")
    private String codeChallengeMethod;

    @ApiModelProperty("是否限制用户登录（0.不开启，1.开启）")
    private Boolean isRestrictLogin;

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
