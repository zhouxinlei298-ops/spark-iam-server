package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * Just认证来源选项展示对象。
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
@Data
@AllArgsConstructor
@ApiModel(value = "JustAuthSourceOptionVO", description = "JustAuth source 可选项")
public class JustAuthSourceOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "提交给服务端的 JustAuth source")
    private String value;

    @ApiModelProperty(value = "供应商中文显示名称")
    private String label;
}
