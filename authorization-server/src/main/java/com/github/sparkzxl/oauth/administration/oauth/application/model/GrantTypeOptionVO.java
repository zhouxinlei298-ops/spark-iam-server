package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

/**
 * OAuth2 授权类型可选项。数据来自 IDM 扩展授权基建：RFC 标准授权来自
 * OAuth2Grant 常量，扩展授权来自已注册的 ExtensionAuthorizationGrantHandler 描述符。
 * 作为前端勾选授权模式的唯一权威来源，取代数据字典。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "GrantTypeOptionVO", description = "OAuth2授权类型可选项")
public class GrantTypeOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "授权类型值，如 authorization_code")
    private String type;

    @ApiModelProperty(value = "展示名；扩展授权来自描述符，标准授权回退为类型值")
    private String displayName;

    @ApiModelProperty(value = "是否为 OAuth2 RFC 标准授权类型（扩展授权为 false）")
    private boolean standard;

    @ApiModelProperty(value = "是否支持签发刷新令牌")
    private boolean refreshTokenEnabled;
}
