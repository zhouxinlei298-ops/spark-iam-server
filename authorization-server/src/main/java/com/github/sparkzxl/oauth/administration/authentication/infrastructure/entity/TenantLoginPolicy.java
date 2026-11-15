package com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户登录策略实体
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:24:00
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_login_policy")
@ApiModel(value = "TenantLoginPolicy对象", description = "租户登录策略")
public class TenantLoginPolicy implements Serializable {

    private static final long serialVersionUID = -8713509401609168257L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("注册模式：DISABLED/SELF_SERVICE/INVITE_ONLY/APPROVAL_REQUIRED")
    @TableField("registration_mode")
    private String registrationMode;

    @ApiModelProperty("允许登录方式，逗号分隔")
    @TableField("allowed_login_methods")
    private String allowedLoginMethods;

    @ApiModelProperty("允许注册方式，逗号分隔")
    @TableField("registration_methods")
    private String registrationMethods;

    @ApiModelProperty("公开注册用户类型：master 或 system，非 master 租户仅允许 system")
    @TableField("registration_user_type")
    private String registrationUserType;

    @ApiModelProperty("是否允许密码重置")
    @TableField("password_reset_enabled")
    private Boolean passwordResetEnabled;

    @ApiModelProperty("允许密码重置验证方式，逗号分隔")
    @TableField("password_reset_methods")
    private String passwordResetMethods;

    @ApiModelProperty("是否允许记住我")
    @TableField("remember_me_enabled")
    private Boolean rememberMeEnabled;

    @ApiModelProperty("记住我最长会话秒数；0 表示关闭")
    @TableField("remember_me_max_age_seconds")
    private Integer rememberMeMaxAgeSeconds;

    @ApiModelProperty("密码重置后是否撤销既有会话")
    @TableField("revoke_sessions_after_reset")
    private Boolean revokeSessionsAfterReset;

    @ApiModelProperty("状态：0-禁用，1-启用")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("乐观锁版本")
    @Version
    @TableField("version")
    private Integer version;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("创建人")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新人")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

}
