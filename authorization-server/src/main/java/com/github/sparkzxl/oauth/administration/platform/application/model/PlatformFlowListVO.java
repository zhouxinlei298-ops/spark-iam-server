package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

/**
 * 平台 Flow 类型及其版本分组列表响应。
 *
 * @author zhouxinlei
 * @since 2026-08-08
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "PlatformFlowListVO", description = "平台 Flow 类型版本分组")
public class PlatformFlowListVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "Flow 类型编码", example = "browser")
    private String flowType;

    @ApiModelProperty(value = "Flow 类型文案", example = "浏览器授权登录")
    private String flowTypeName;

    @ApiModelProperty(value = "当前已发布版本")
    private PlatformFlowVersionVO published;

    @ApiModelProperty(value = "草稿版本")
    private List<PlatformFlowVersionVO> drafts = new ArrayList<PlatformFlowVersionVO>();

    @ApiModelProperty(value = "已退役版本")
    private List<PlatformFlowVersionVO> retired = new ArrayList<PlatformFlowVersionVO>();
}
