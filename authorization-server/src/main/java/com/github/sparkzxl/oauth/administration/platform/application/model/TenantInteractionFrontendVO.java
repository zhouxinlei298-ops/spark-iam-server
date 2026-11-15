package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 租户交互页前端绑定视图。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantInteractionFrontendVO", description = "租户交互页前端绑定视图")
public class TenantInteractionFrontendVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("租户ID")
    private String tenantId;

    @ApiModelProperty("租户名称")
    private String tenantName;

    @ApiModelProperty("前端应用ID")
    private String frontendAppId;

    @ApiModelProperty("绑定状态")
    private String status;

    @ApiModelProperty("发布版本")
    private Integer publishedVersion;

    @ApiModelProperty("乐观锁版本")
    private Integer version;

    @ApiModelProperty("可选前端应用ID")
    private List<String> frontendAppIds = new ArrayList<>();
}
