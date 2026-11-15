package com.github.sparkzxl.oauth.administration.authentication.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户登录页公开策略视图
 * </p>
 * <p>
 * 仅包含登录页渲染所需能力开关，不暴露内部管理配置。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "PublicTenantAuthPolicyView", description = "租户登录页公开策略视图")
public class PublicTenantAuthPolicyView implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("是否展示独立注册入口")
    private Boolean registrationEnabled;

    @ApiModelProperty("是否展示忘记密码入口")
    private Boolean passwordResetEnabled;

    @ApiModelProperty("是否展示记住我")
    private Boolean rememberMeEnabled;

    @ApiModelProperty("记住我有效秒数")
    private Integer rememberMeMaxAgeSeconds;

    @ApiModelProperty("允许的登录方式")
    private List<String> enabledLoginMethods;

    @ApiModelProperty("密码输入约束")
    private PasswordPolicyView passwordPolicy;

    @ApiModelProperty("认证页品牌投影；仅来自已发布快照")
    private AuthPageAppearanceView appearance;

    /**
     * <p>
     * 登录页密码输入约束
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-08-27 00:00:00
     */
    @Getter
    @Setter
    @Accessors(chain = true)
    @ApiModel(value = "PublicTenantAuthPasswordPolicyView", description = "登录页密码输入约束")
    public static class PasswordPolicyView implements Serializable {

        private static final long serialVersionUID = 1L;

        @ApiModelProperty("密码最小长度")
        private Integer minLength;

        @ApiModelProperty("是否要求大小写字母")
        private Boolean requireMixedCase;
    }
}
