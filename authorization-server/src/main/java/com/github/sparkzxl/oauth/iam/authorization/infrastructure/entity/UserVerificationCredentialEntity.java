package com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity;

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
 * 用户附加验证凭据。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_user_verification_credential")
@ApiModel(value = "UserVerificationCredentialEntity", description = "用户附加验证凭据")
public class UserVerificationCredentialEntity implements Serializable {

    private static final long serialVersionUID = -2815652835361196749L;
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @ApiModelProperty("主键ID")
    private Long id;

    @TableField("tenant_id")
    @ApiModelProperty("租户ID")
    private String tenantId;

    @TableField("user_id")
    @ApiModelProperty("用户ID")
    private Long userId;

    @TableField("instance_id")
    @ApiModelProperty("同类型多实例标识")
    private String instanceId;

    @TableField("verification_method")
    @ApiModelProperty("附加验证方法：TOTP/SMS_OTP/RECOVERY_CODE")
    private String verificationMethod;

    @TableField("status")
    @ApiModelProperty("状态：ACTIVE/DISABLED/RETIRING")
    private String status;

    @TableField("display_name")
    @ApiModelProperty("显示名称")
    private String displayName;

    @TableField("secret_ciphertext")
    @ApiModelProperty("密钥密文")
    private String secretCiphertext;

    @TableField("secret_key_version")
    @ApiModelProperty("密钥加密版本")
    private Integer secretKeyVersion;

    @TableField("target_ciphertext")
    @ApiModelProperty("投递目标密文")
    private String targetCiphertext;

    @TableField("target_masked")
    @ApiModelProperty("脱敏投递目标")
    private String targetMasked;

    @TableField("configuration_json")
    @ApiModelProperty("配置JSON")
    private String configurationJson;

    @TableField("verified_at")
    @ApiModelProperty("验证时间")
    private LocalDateTime verifiedAt;

    @TableField("last_used_at")
    @ApiModelProperty("最近使用时间")
    private LocalDateTime lastUsedAt;

    @TableField("failure_count")
    @ApiModelProperty("连续失败次数")
    private Integer failureCount;

    @TableField("locked_until")
    @ApiModelProperty("锁定截止时间")
    private LocalDateTime lockedUntil;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    @ApiModelProperty("创建时间")
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    @ApiModelProperty("更新时间")
    private LocalDateTime updatedAt;
}
