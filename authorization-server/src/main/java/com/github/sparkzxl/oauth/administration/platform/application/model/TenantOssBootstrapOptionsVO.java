package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 新租户OSS初始化可选项。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "TenantOssBootstrapOptionsVO", description = "新租户OSS初始化可选项")
public class TenantOssBootstrapOptionsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("平台默认授权")
    private List<TenantOssBindingOptionVO> platformDefaults = new ArrayList<>();

    @ApiModelProperty("可选择的目标和配置组合")
    private List<TenantOssBindingOptionVO> selectableBindings = new ArrayList<>();
}
