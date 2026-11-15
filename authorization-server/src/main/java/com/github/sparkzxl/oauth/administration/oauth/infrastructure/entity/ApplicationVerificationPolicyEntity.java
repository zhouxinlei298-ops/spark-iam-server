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
 * 应用附加验证策略。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application_verification_policy")
@ApiModel(value = "ApplicationVerificationPolicyEntity", description = "应用附加验证策略")
public class ApplicationVerificationPolicyEntity implements Serializable {

    private static final long serialVersionUID = 6696873919617110566L;
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @ApiModelProperty("主键ID")
    private Long id;

    @TableField("tenant_id")
    @ApiModelProperty("租户ID")
    private String tenantId;

    @TableField("app_id")
    @ApiModelProperty("应用ID")
    private String appId;

    @TableField("enabled")
    @ApiModelProperty("启用")
    private Boolean enabled;

    @TableField("policy_kind")
    @ApiModelProperty("策略类型：TWO_FACTOR")
    private String policyKind;

    @TableField("trigger_mode")
    @ApiModelProperty("触发模式：ALWAYS/ON_SENSITIVE/ON_HIGH_ACR")
    private String triggerMode;

    @TableField("trigger_scopes")
    @ApiModelProperty("触发Scope")
    private String triggerScopes;

    @TableField("allowed_verification_methods")
    @ApiModelProperty("允许验证方法")
    private String allowedVerificationMethods;

    @TableField("default_verification_method")
    @ApiModelProperty("默认验证方法")
    private String defaultVerificationMethod;

    @TableField("user_choice_allowed")
    @ApiModelProperty("用户可选")
    private Boolean userChoiceAllowed;

    @TableField("authentication_method_rules")
    @ApiModelProperty("认证方法规则")
    private String authenticationMethodRules;

    @TableField("target_acr")
    @ApiModelProperty("目标ACR")
    private String targetAcr;

    @TableField("enrollment_guidance_message")
    @ApiModelProperty("未绑定附加验证时的引导文案；为空时前端使用内置默认文案")
    private String enrollmentGuidanceMessage;

    @TableField("enrollment_guidance_url")
    @ApiModelProperty("未绑定附加验证时的引导跳转目标；为空时前端回退到「安全设置」")
    private String enrollmentGuidanceUrl;

    @TableField("remember_device")
    @ApiModelProperty("记住设备")
    private Boolean rememberDevice;

    @TableField("created_at")
    @ApiModelProperty("创建时间")
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    @ApiModelProperty("更新时间")
    private LocalDateTime updatedAt;
}
