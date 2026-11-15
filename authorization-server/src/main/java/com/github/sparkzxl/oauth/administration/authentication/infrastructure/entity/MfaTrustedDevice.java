package com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity;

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
 * MFA可信设备凭证
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_mfa_trusted_device")
@ApiModel(value = "MfaTrustedDevice对象", description = "MFA可信设备凭证")
public class MfaTrustedDevice implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("应用ID，MFA策略作用域")
    @TableField("app_id")
    private String appId;

    @ApiModelProperty("用户ID，绑定主体")
    @TableField("user_id")
    private Long userId;

    @ApiModelProperty("设备凭证哈希，仅存hash永不存明文")
    @TableField("device_hash")
    private String deviceHash;

    @ApiModelProperty("建立信任时满足的ACR等级")
    @TableField("acr")
    private String acr;

    @ApiModelProperty("建立时UA快照，便于人工识别")
    @TableField("user_agent")
    private String userAgent;

    @ApiModelProperty("建立时IP快照")
    @TableField("client_ip")
    private String clientIp;

    @ApiModelProperty("签发时间（完成MFA时）")
    @TableField("issued_at")
    private LocalDateTime issuedAt;

    @ApiModelProperty("过期时间（issued_at + remember_ttl）")
    @TableField("expires_at")
    private LocalDateTime expiresAt;

    @ApiModelProperty("撤销时间，NULL表示有效")
    @TableField("revoked_at")
    private LocalDateTime revokedAt;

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
