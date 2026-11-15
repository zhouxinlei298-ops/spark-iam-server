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
 * 应用令牌TTL覆盖策略更新对象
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
@ApiModel(value = "ApplicationTokenPolicyUpdateDTO", description = "应用令牌TTL覆盖策略更新对象")
public class ApplicationTokenPolicyUpdateDTO implements Serializable {


    private static final long serialVersionUID = 1L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "应用ID")
    private String appId;

    @ApiModelProperty(value = "access token TTL覆盖", example = "1")
    private Integer accessTokenTtlOverride;

    @ApiModelProperty(value = "refresh token TTL覆盖", example = "1")
    private Integer refreshTokenTtlOverride;

    @ApiModelProperty(value = "authorization code TTL覆盖", example = "1")
    private Integer authorizationCodeTtlOverride;

    @ApiModelProperty(value = "ID token TTL覆盖", example = "1")
    private Integer idTokenTtlOverride;

}
