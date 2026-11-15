package com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用安全策略
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application_security_policy")
@ApiModel(value = "ApplicationSecurityPolicy对象", description = "应用安全策略")
public class ApplicationSecurityPolicy implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("应用ID")
    @TableField("app_id")
    private String appId;

    @ApiModelProperty("客户端认证最大失败次数")
    @TableField("client_auth_max_attempts")
    private Integer clientAuthMaxAttempts;

    @ApiModelProperty("资源拥有者凭据认证最大失败次数")
    @TableField("credential_auth_max_attempts")
    private Integer credentialAuthMaxAttempts;

    @ApiModelProperty("认证失败统计窗口(秒)")
    @TableField("attempt_window_seconds")
    private Integer attemptWindowSeconds;

    @ApiModelProperty("锁定时长(秒)")
    @TableField("lock_duration_seconds")
    private Integer lockDurationSeconds;

    @ApiModelProperty("IP白名单")
    @TableField("ip_allowlist")
    private String ipAllowlist;

    @ApiModelProperty("IP黑名单")
    @TableField("ip_blocklist")
    private String ipBlocklist;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
