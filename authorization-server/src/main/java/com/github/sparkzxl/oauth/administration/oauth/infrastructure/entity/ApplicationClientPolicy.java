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
 * 应用客户端策略配置
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application_client_policy")
@ApiModel(value = "ApplicationClientPolicy对象", description = "应用客户端策略配置")
public class ApplicationClientPolicy implements Serializable {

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

    @ApiModelProperty("ID Token签名算法")
    @TableField("id_token_signed_response_alg")
    private String idTokenSignedResponseAlg;

    @ApiModelProperty("令牌端点签名算法")
    @TableField("token_endpoint_auth_signing_alg")
    private String tokenEndpointAuthSigningAlg;

    @ApiModelProperty("令牌端点认证方式")
    @TableField("token_endpoint_auth_method")
    private String tokenEndpointAuthMethod;

    @ApiModelProperty("退出确认策略")
    @TableField("logout_confirmation_policy")
    private String logoutConfirmationPolicy;

    @ApiModelProperty("主体类型")
    @TableField("subject_type")
    private String subjectType;

    @ApiModelProperty("受控抓取的sector identifier URI")
    @TableField("sector_identifier_uri")
    private String sectorIdentifierUri;

    @ApiModelProperty("受控抓取的客户端公钥JWKS URI")
    @TableField("jwks_uri")
    private String jwksUri;

    @ApiModelProperty("仅客户端公钥JWK集，禁止私钥参数")
    @TableField("jwks")
    private String jwks;

    @ApiModelProperty("是否要求auth_time")
    @TableField("require_auth_time")
    private Boolean requireAuthTime;

    @ApiModelProperty("默认最大认证时长")
    @TableField("default_max_age_seconds")
    private Integer defaultMaxAgeSeconds;

    @ApiModelProperty("默认ACR值")
    @TableField("default_acr_values")
    private String defaultAcrValues;

    @ApiModelProperty("客户端最低ACR；低于该等级的请求强制升级")
    @TableField("minimum_acr_value")
    private String minimumAcrValue;

    @ApiModelProperty("客户端自定义ACR→LoA秩映射（JSON 对象）")
    @TableField("acr_loa_map")
    private String acrLoaMap;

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
