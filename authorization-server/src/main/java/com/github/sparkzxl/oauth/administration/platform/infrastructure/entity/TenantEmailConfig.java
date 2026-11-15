package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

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
 * 租户邮件配置
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("tenant_email_config")
@ApiModel(value = "TenantEmailConfig对象", description = "租户邮件配置")
public class TenantEmailConfig implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("SMTP地址")
    @TableField("smtp_host")
    private String smtpHost;

    @ApiModelProperty("SMTP端口")
    @TableField("smtp_port")
    private Integer smtpPort;

    @ApiModelProperty("SMTP账号")
    @TableField("username")
    private String username;

    @ApiModelProperty("SMTP密码信封加密密文或密钥服务引用")
    @TableField("password_encrypted")
    private String passwordEncrypted;

    @ApiModelProperty("密文加密密钥版本")
    @TableField("password_key_version")
    private String passwordKeyVersion;

    @ApiModelProperty("加密方式")
    @TableField("encryption")
    private String encryption;

    @ApiModelProperty("发件人地址")
    @TableField("from_address")
    private String fromAddress;

    @ApiModelProperty("是否启用")
    @TableField("enabled")
    private Boolean enabled;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
