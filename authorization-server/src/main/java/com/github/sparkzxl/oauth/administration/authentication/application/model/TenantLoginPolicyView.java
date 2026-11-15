package com.github.sparkzxl.oauth.administration.authentication.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户登录策略管理视图
 * </p>
 * <p>
 * 面向租户管理员展示当前登录策略和部署级记住我硬上限。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantLoginPolicyView", description = "租户登录策略管理视图")
public class TenantLoginPolicyView implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("注册模式")
    private String registrationMode;

    @ApiModelProperty("允许登录方式，逗号分隔")
    private String allowedLoginMethods;

    @ApiModelProperty("允许注册方式，逗号分隔")
    private String registrationMethods;

    @ApiModelProperty("公开注册用户类型")
    private String registrationUserType;

    @ApiModelProperty("是否允许密码重置")
    private Boolean passwordResetEnabled;

    @ApiModelProperty("允许密码重置验证方式，逗号分隔")
    private String passwordResetMethods;

    @ApiModelProperty("是否允许记住我")
    private Boolean rememberMeEnabled;

    @ApiModelProperty("记住我最长会话秒数")
    private Integer rememberMeMaxAgeSeconds;

    @ApiModelProperty("密码重置后是否撤销既有会话")
    private Boolean revokeSessionsAfterReset;

    @ApiModelProperty("乐观锁版本")
    private Integer version;

    @ApiModelProperty("部署允许的记住我最大秒数")
    private Integer rememberMeMaxAgeSecondsLimit;

    @ApiModelProperty("租户 Passkey RP 是否启用")
    private Boolean passkeyRpEnabled;

    @ApiModelProperty("租户 Passkey RP ID")
    private String passkeyRpId;

    @ApiModelProperty("租户 Passkey 精确 origin，逗号分隔")
    private String passkeyRpOrigins;
}
