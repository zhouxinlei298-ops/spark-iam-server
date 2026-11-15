package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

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
 * 社交供应商密钥审计
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 18:52:37
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_social_provider_secret_audit")
@ApiModel(value = "SocialProviderSecretAudit对象", description = "社交供应商密钥审计")
public class SocialProviderSecretAudit implements Serializable {

    private static final long serialVersionUID = 3299611330806252171L;
    @ApiModelProperty("主键 ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("供应商配置 ID")
    @TableField("provider_config_id")
    private Long providerConfigId;

    @ApiModelProperty("租户 ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("密钥写入操作者")
    @TableField("operator_user_id")
    private Long operatorUserId;

    @ApiModelProperty("密钥写入操作者姓名")
    @TableField("operator_user_name")
    private String operatorUserName;

    @ApiModelProperty("WRITE 或 ROTATE")
    @TableField("operation")
    private String operation;

    @ApiModelProperty("密钥引用的 SHA-256 摘要")
    @TableField("reference_digest")
    private String referenceDigest;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;
}
