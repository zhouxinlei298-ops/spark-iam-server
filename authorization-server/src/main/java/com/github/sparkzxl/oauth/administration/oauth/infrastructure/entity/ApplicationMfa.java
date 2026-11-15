package com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity;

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
 * 应用多因素认证配置
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application_mfa")
@ApiModel(value = "ApplicationMfa对象", description = "应用多因素认证配置")
public class ApplicationMfa implements Serializable {

    private static final long serialVersionUID = 1171729014023303838L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("应用ID")
    @TableField("app_id")
    private String appId;

    @ApiModelProperty("MFA场景")
    @TableField("scene")
    private String scene;

    @ApiModelProperty("触发模式 ALWAYS/ON_SENSITIVE/ON_HIGH_ACR")
    @TableField("trigger_mode")
    private String triggerMode;

    @ApiModelProperty("触发scope，逗号分隔")
    @TableField("trigger_scopes")
    private String triggerScopes;

    @ApiModelProperty("通道优先级，逗号分隔 如 totp,sms,email")
    @TableField("channel_priority")
    private String channelPriority;

    @ApiModelProperty("目标ACR urn:spark-iam:acr:mfa / :mfa-strong")
    @TableField("target_acr")
    private String targetAcr;

    @ApiModelProperty("是否记住设备(0:否,1:是)")
    @TableField("remember_device")
    private Boolean rememberDevice;

    @ApiModelProperty("记住设备时长(秒)")
    @TableField("remember_ttl")
    private Integer rememberTtl;

    @ApiModelProperty("整条规则开关(0:禁用,1:启用)")
    @TableField("enabled")
    private Boolean enabled;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;
}
