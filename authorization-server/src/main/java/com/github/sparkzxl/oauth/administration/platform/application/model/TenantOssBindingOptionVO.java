package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 新租户可选择的OSS初始化项，不暴露凭据与存储连接细节。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "TenantOssBindingOptionVO", description = "新租户可选择的OSS初始化项")
public class TenantOssBindingOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("消费服务编码")
    private String serviceCode;

    @ApiModelProperty("OSS用途编码")
    private String purpose;

    @ApiModelProperty("存储配置ID")
    private String configId;

    @ApiModelProperty("存储配置名称")
    private String configName;

    @ApiModelProperty("是否允许新写入")
    private Boolean writeEnabled;

    @ApiModelProperty("规范化附件格式")
    private String fileFormats;

    @ApiModelProperty("发布目标ID")
    private String targetId;

    @ApiModelProperty("发布目标名称")
    private String targetName;

    @ApiModelProperty("租户范围：ALL或SELECTED")
    private String tenantScope;
}
