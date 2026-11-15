package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用客户端策略配置DTO对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ApplicationClientPolicyDTO", description = "应用客户端策略配置DTO对象")
public class ApplicationClientPolicyDTO implements Serializable {


    private static final long serialVersionUID = 1L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "应用ID")
    private String appId;

    @ApiModelProperty(value = "ID Token签名算法")
    private String idTokenSignedResponseAlg;

    @ApiModelProperty(value = "令牌端点签名算法")
    private String tokenEndpointAuthSigningAlg;

    @ApiModelProperty(value = "令牌端点认证方式")
    private String tokenEndpointAuthMethod;

    @ApiModelProperty(value = "主体类型")
    private String subjectType;

    @ApiModelProperty(value = "受控抓取的sector identifier URI")
    private String sectorIdentifierUri;

    @ApiModelProperty(value = "受控抓取的客户端公钥JWKS URI")
    private String jwksUri;

    @ApiModelProperty(value = "仅客户端公钥JWK集，禁止私钥参数")
    private String jwks;

    @ApiModelProperty(value = "是否要求auth_time", example = "1")
    private Boolean requireAuthTime;

    @ApiModelProperty(value = "默认最大认证时长", example = "1")
    private Integer defaultMaxAgeSeconds;

    @ApiModelProperty(value = "默认ACR值")
    private String defaultAcrValues;
    /**
     * 客户端最低 ACR；低于该等级的授权请求强制升级。
     */
    private String minimumAcrValue;

    @ApiModelProperty(value = "客户端自定义ACR→LoA秩映射（JSON 对象）")
    private String acrLoaMap;


}
