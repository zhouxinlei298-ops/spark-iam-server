package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 租户初始化模板管理视图。
 *
 * @author zhouxinlei
 * @since 2026-11-22
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantBootstrapTemplateManageVO", description = "租户初始化模板管理视图")
public class TenantBootstrapTemplateManageVO {

    @ApiModelProperty("模板编码")
    private String templateCode;

    @ApiModelProperty("模板名称")
    private String templateName;

    @ApiModelProperty("初始化计划内容（JSON）")
    private String content;

    @ApiModelProperty("是否启用")
    private Boolean status;

    @ApiModelProperty("内容版本号")
    private Integer version;

    @ApiModelProperty("更新时间")
    private LocalDateTime updatedAt;
}
