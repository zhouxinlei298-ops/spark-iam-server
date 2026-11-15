package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 新租户OSS用途绑定初始化参数。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "TenantOssBindingDTO", description = "新租户OSS用途绑定初始化参数")
public class TenantOssBindingDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("授权消费服务编码")
    @NotBlank
    @Pattern(regexp = "[a-z][a-z0-9-]{0,63}")
    private String serviceCode;

    @ApiModelProperty("OSS用途编码")
    @NotBlank
    @Size(max = 64)
    private String purpose;

    @ApiModelProperty("平台OSS存储配置ID")
    @NotNull
    private Long configId;

    @ApiModelProperty("平台OSS发布目标ID")
    @NotNull
    private Long targetId;

    @ApiModelProperty("是否启用，默认启用")
    private Boolean enabled;
}
