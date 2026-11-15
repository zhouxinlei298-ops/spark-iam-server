package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 平台OSS分发目标状态VO对象
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "OssPublicationTargetStatusVO", description = "平台OSS分发目标状态VO对象")
public class OssPublicationTargetStatusVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("分发目标定义")
    private OssPublicationTargetVO definition;

    @ApiModelProperty("发布状态")
    private OssPublicationStatus publication;
}
