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
 * Scope扩展声明映射器更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ScopeClaimMapperUpdateDTO", description = "Scope扩展声明映射器更新对象")
public class ScopeClaimMapperUpdateDTO implements Serializable {

    private static final long serialVersionUID = -2294915811527247083L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "scope编码，引用 sys_oauth_scope.scope_code")
    private String scopeCode;

    @ApiModelProperty(value = "声明名称，如 mfa_enabled / userType")
    private String claimName;

    @ApiModelProperty(value = "来源类型 USER_ATTRIBUTE/USER_PROPERTY/STATIC")
    private String sourceType;

    @ApiModelProperty(value = "来源表达式：属性键/属性名/静态字面值")
    private String sourceExpr;

    @ApiModelProperty(value = "目标令牌位置，逗号分隔")
    private String tokenTargets;

    @ApiModelProperty(value = "是否需要确认授权", example = "1")
    private Boolean consentRequired;

    @ApiModelProperty(value = "是否系统锁定（平台内置不可改）", example = "1")
    private Boolean isSystemLocked;

    @ApiModelProperty(value = "排序号（声明输出顺序）", example = "1")
    private Integer sortOrder;

    @ApiModelProperty(value = "是否启用 0禁用/1启用", example = "1")
    private Boolean enabled;

}
