package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 新租户初始化模板摘要。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Builder
@Accessors(chain = true)
@ApiModel(value = "TenantBootstrapTemplateVO", description = "新租户初始化模板摘要")
public class TenantBootstrapTemplateVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("模板编码")
    private String templateCode;

    @ApiModelProperty("模板名称")
    private String templateName;

    @ApiModelProperty("字段数量")
    private Integer fieldCount;
}
