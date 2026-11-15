package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 客户端配置漂移计划请求
 * </p>
 * <p>
 * 只接受「要修的漂移类别」，不接受任何前端传入的域名或目标值。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ClientConfigDriftRequest", description = "客户端配置漂移计划请求")
public class ClientConfigDriftRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("要修复的漂移类别；为空表示全部类别")
    private List<String> categories;
}
