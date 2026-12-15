package com.github.sparkzxl.oauth.administration.authentication.application.model;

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
 * 租户SSO策略DTO对象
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
@ApiModel(value = "TenantSsoPolicyDTO", description = "租户SSO策略DTO对象")
public class TenantSsoPolicyDTO implements Serializable {

    private static final long serialVersionUID = -543079376927316304L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "是否启用SSO 0否/1是", example = "1")
    private Boolean enabled;

    @ApiModelProperty(value = "空闲超时秒数", example = "1")
    private Integer idleTimeoutSeconds;

    @ApiModelProperty(value = "最大生命周期秒数", example = "1")
    private Integer maxLifetimeSeconds;

}
