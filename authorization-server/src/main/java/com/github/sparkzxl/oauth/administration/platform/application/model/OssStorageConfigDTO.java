package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 平台OSS存储配置查询对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssStorageConfigDTO", description = "平台OSS存储配置查询对象")
public class OssStorageConfigDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("固定客户端编码")
    private String clientId;

    @ApiModelProperty("配置名称")
    private String name;

    @ApiModelProperty("OSS用途编码")
    private String purpose;

    @ApiModelProperty("供应商类型编码")
    private String clientType;
}
