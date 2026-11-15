package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 平台OSS分发目标选项VO对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssPublicationTargetOptionVO", description = "平台OSS分发目标选项VO对象")
public class OssPublicationTargetOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("可选命名空间")
    private List<String> namespaces = new ArrayList<>();

    @ApiModelProperty("可选分组")
    private List<String> groups = new ArrayList<>();

    @ApiModelProperty("可选消费服务")
    private List<String> services = new ArrayList<>();

    @ApiModelProperty("可选启用租户")
    private List<String> tenants = new ArrayList<>();
}
