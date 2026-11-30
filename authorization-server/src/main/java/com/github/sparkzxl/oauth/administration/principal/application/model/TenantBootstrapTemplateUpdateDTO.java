package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 租户初始化模板更新参数。
 *
 * @author zhouxinlei
 * @since 2026-11-22
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantBootstrapTemplateUpdateDTO", description = "租户初始化模板更新参数")
public class TenantBootstrapTemplateUpdateDTO {

    @ApiModelProperty("模板编码（当前仅支持 standard）")
    @NotBlank(message = "模板编码不能为空")
    @Size(max = 64, message = "模板编码长度不能超过64个字符")
    private String templateCode;

    @ApiModelProperty("模板名称")
    @Size(max = 128, message = "模板名称长度不能超过128个字符")
    private String templateName;

    @ApiModelProperty("初始化计划内容（JSON，结构对齐 TenantBootstrapPlan）")
    @NotBlank(message = "模板内容不能为空")
    private String content;

    @ApiModelProperty("是否启用")
    private Boolean status;
}
