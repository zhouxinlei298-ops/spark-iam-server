package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 交互页前端登记只读视图。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "InteractionFrontendVO", description = "交互页前端登记只读视图")
public class InteractionFrontendVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("前端应用ID")
    private String appId;

    @ApiModelProperty("前端origin")
    private URI origin;

    @ApiModelProperty("页面路径模板，{tenant}占位符可选")
    private String basePath;

    @ApiModelProperty("契约版本")
    private String contractVersion;

    @ApiModelProperty("支持页面与前端路径")
    private List<InteractionFrontendPageVO> pages = new ArrayList<>();

    @ApiModelProperty("状态：ACTIVE、DRAIN")
    private String status;

    @ApiModelProperty("是否默认前端")
    private Boolean defaultFrontend;
}
