package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * 全局Scope目录更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 09:58:26
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "OauthScopeUpdateDTO", description = "全局Scope目录更新对象")
public class OauthScopeUpdateDTO implements Serializable {

    private static final long serialVersionUID = 4735463426412704320L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "scope编码")
    private String scopeCode;

    @ApiModelProperty(value = "scope名称")
    private String scopeName;

    @ApiModelProperty(value = "类型 STANDARD/CUSTOM")
    private String scopeType;

    @ApiModelProperty(value = "描述")
    private String description;

    @ApiModelProperty(value = "是否系统锁定", example = "1")
    private Boolean isSystemLocked;

    @ApiModelProperty(value = "是否需要确认授权", example = "1")
    private Boolean consentRequired;

    @ApiModelProperty(value = "是否在同意页显示", example = "1")
    private Boolean displayOnConsent;

    @ApiModelProperty(value = "是否发布到 OIDC Discovery", example = "1")
    private Boolean discoveryEnabled;

    @ApiModelProperty(value = "状态")
    private Boolean status;

}
