package com.github.sparkzxl.oauth.administration.authentication.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户PasskeyRP配置分页查询条件
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantPasskeyRpConfigQueryDTO", description = "租户PasskeyRP配置分页查询条件")
public class TenantPasskeyRpConfigQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("租户id，模糊匹配")
    private String tenantId;

    @ApiModelProperty("租户名称，模糊匹配")
    private String tenantName;
}
