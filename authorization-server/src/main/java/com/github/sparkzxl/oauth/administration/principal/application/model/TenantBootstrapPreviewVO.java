package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Builder;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 新租户初始化预览结果。
 *
 * <p>预览只校验并展示受控初始化契约，不返回管理员密码。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Builder
@Accessors(chain = true)
@ApiModel(value = "TenantBootstrapPreviewVO", description = "新租户初始化预览结果")
public class TenantBootstrapPreviewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("租户ID，空表示提交时自动生成")
    private String tenantId;

    @ApiModelProperty("租户名称")
    private String tenantName;

    @ApiModelProperty("管理员登录名")
    private String adminUsername;

    @ApiModelProperty("应用初始化结果")
    private List<TenantBootstrapApplicationDTO> applications;

    @ApiModelProperty("数据模板")
    private List<TenantBootstrapTemplateVO> templates;

    @ApiModelProperty("初始化角色数量，含管理员角色")
    private Integer roleCount;

    @ApiModelProperty("OSS是否初始化")
    private Boolean ossEnabled;
}
