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
 * 社交供应商配置
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_social_provider_config")
@ApiModel(value = "SocialProviderConfig对象", description = "社交供应商配置")
public class SocialProviderConfig implements Serializable {

    private static final long serialVersionUID = 3693391838808990731L;
    @ApiModelProperty("主键 ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("对 IAM 暴露的稳定供应商配置 ID")
    @TableField("public_id")
    private String publicId;

    @ApiModelProperty("租户 ID")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("供应商目录 ID")
    @TableField("provider_id")
    private Long providerId;

    @ApiModelProperty("租户内供应商配置编码")
    @TableField("config_code")
    private String configCode;

    @ApiModelProperty("供应商配置展示名称覆盖")
    @TableField("display_name")
    private String displayName;

    @ApiModelProperty("登录入口展示排序")
    @TableField("display_order")
    private Integer displayOrder;

    @ApiModelProperty("入口模式：SELECT、DEFAULT、AUTO_REDIRECT；每租户至多一个 AUTO_REDIRECT")
    @TableField("entry_mode")
    private String entryMode;

    @ApiModelProperty("REQUIRE_EXISTING、SELF_SERVICE_BIND、AUTO_REGISTER")
    @TableField("binding_policy")
    private String bindingPolicy;

    @ApiModelProperty("第三方客户端 ID")
    @TableField("client_id")
    private String clientId;

    @ApiModelProperty("KMS/Vault/Nacos 加密密钥引用")
    @TableField("client_secret_ref")
    private String clientSecretRef;

    @ApiModelProperty("PENDING_IMPORT、READY、ROTATING")
    @TableField("secret_state")
    private String secretState;

    @ApiModelProperty("供应商配置允许的 scope，空格分隔")
    @TableField("allowed_scopes")
    private String allowedScopes;

    @ApiModelProperty("受 schema 校验的适配器 JSON 设置")
    @TableField("adapter_settings")
    private String adapterSettings;

    @ApiModelProperty("状态：0-禁用，1-启用")
    @TableField("status")
    private Boolean status;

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
