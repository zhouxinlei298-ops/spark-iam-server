package com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * Passkey凭据。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 11:10:00
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_passkey_credential")
@ApiModel(value = "PasskeyCredentialEntity", description = "Passkey凭据")
public class PasskeyCredentialEntity implements Serializable {

    private static final long serialVersionUID = 3098625382365925641L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("用户ID")
    @TableField("user_id")
    private Long userId;

    @ApiModelProperty("WebAuthn用户句柄")
    @TableField("user_handle")
    private String userHandle;

    @ApiModelProperty("WebAuthn凭据ID")
    @TableField("credential_id")
    private String credentialId;

    @ApiModelProperty("COSE公钥")
    @TableField("public_key")
    private byte[] publicKey;

    @ApiModelProperty("签名算法")
    @TableField("alg")
    private Integer alg;

    @ApiModelProperty("RP ID")
    @TableField("rp_id")
    private String rpId;

    @ApiModelProperty("签名计数")
    @TableField("sign_count")
    private Long signCount;

    @ApiModelProperty("允许云备份")
    @TableField("backup_eligible")
    private Boolean backupEligible;

    @ApiModelProperty("云备份状态")
    @TableField("backup_state")
    private Boolean backupState;

    @ApiModelProperty("用户验证完成")
    @TableField("uv_initialized")
    private Boolean uvInitialized;

    @ApiModelProperty("设备名称")
    @TableField("device_name")
    private String deviceName;

    @ApiModelProperty("克隆风险标记")
    @TableField("clone_warning")
    private Boolean cloneWarning;

    @ApiModelProperty("认证器AAGUID")
    @TableField("aaguid")
    private String aaguid;

    @ApiModelProperty("Yubico attestation类型")
    @TableField("attestation_type")
    private String attestationType;

    @ApiModelProperty("attestation statement格式")
    @TableField("attestation_format")
    private String attestationFormat;

    @ApiModelProperty("注册时上报的transport")
    @TableField("transports")
    private String transports;

    @ApiModelProperty("首次克隆风险时间")
    @TableField("clone_warning_at")
    private LocalDateTime cloneWarningAt;

    @ApiModelProperty("状态：ACTIVE/DISABLED/REVOKED")
    @TableField("status")
    private String status;

    @ApiModelProperty("最近使用时间")
    @TableField("last_used_at")
    private LocalDateTime lastUsedAt;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("乐观锁版本")
    @Version
    @TableField("version")
    private Integer version;
}
