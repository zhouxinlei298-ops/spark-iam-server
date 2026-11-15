package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import javax.validation.Valid;
import javax.validation.constraints.Size;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 新租户OSS初始化参数；只允许授权既有平台配置，不允许创建存储位置或凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "TenantOssBootstrapDTO", description = "新租户OSS初始化参数")
public class TenantOssBootstrapDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("是否初始化OSS授权")
    private Boolean enabled = Boolean.FALSE;

    @ApiModelProperty("待初始化的用途绑定")
    @Valid
    @Size(max = 20)
    private List<TenantOssBindingDTO> bindings = new ArrayList<>();
}
