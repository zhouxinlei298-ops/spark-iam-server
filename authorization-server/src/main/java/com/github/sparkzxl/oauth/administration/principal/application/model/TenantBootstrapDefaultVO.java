package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Builder;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 新租户初始化默认模板。
 *
 * <p>只返回可展示的模板契约，不包含管理员密码和环境地址。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Builder
@Accessors(chain = true)
@ApiModel(value = "TenantBootstrapDefaultVO", description = "新租户初始化默认模板")
public class TenantBootstrapDefaultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("推荐管理员登录名")
    private String adminUsername;

    @ApiModelProperty("应用初始化模板")
    private List<TenantBootstrapApplicationDTO> applications;

    @ApiModelProperty("数据模板")
    private List<TenantBootstrapTemplateVO> templates;

    @ApiModelProperty("角色组数量")
    private Integer roleGroupCount;

    @ApiModelProperty("组织组数量")
    private Integer organizationGroupCount;

    @ApiModelProperty("岗位组数量")
    private Integer stationGroupCount;
}
