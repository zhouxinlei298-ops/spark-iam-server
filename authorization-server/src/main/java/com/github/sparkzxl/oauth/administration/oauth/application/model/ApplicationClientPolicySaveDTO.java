package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import javax.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用客户端策略配置保存对象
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
@ApiModel(value = "ApplicationClientPolicySaveDTO", description = "应用客户端策略配置保存对象")
public class ApplicationClientPolicySaveDTO implements Serializable {


    private static final long serialVersionUID = 1L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "应用ID")
    @NotBlank(message = "应用ID不能为空")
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
     * 客户端最低 ACR；必须是已登记的等级 URN。
     */
    private String minimumAcrValue;

    @ApiModelProperty(value = "客户端自定义ACR→LoA秩映射（JSON 对象）")
    private String acrLoaMap;


}
