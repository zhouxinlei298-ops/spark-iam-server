package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用多因素认证配置更新对象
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
@ApiModel(value = "ApplicationMfaUpdateDTO", description = "应用多因素认证配置更新对象")
public class ApplicationMfaUpdateDTO implements Serializable {

    private static final long serialVersionUID = -3856258878234238976L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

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
}
