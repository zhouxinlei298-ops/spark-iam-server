package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 租户交互页前端绑定保存命令。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantInteractionFrontendSaveCommand", description = "租户交互页前端绑定保存命令")
public class TenantInteractionFrontendSaveCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "租户ID", required = true)
    @NotBlank(message = "租户不能为空")
    private String tenantId;

    @ApiModelProperty(value = "前端应用ID", required = true)
    @NotBlank(message = "前端应用ID不能为空")
    private String frontendAppId;

    @ApiModelProperty(value = "绑定状态：DRAFT、PUBLISHED、DISABLED", required = true)
    @NotBlank(message = "绑定状态不能为空")
    private String status;

    @ApiModelProperty("乐观锁版本；新建为空，更新必填")
    private Integer version;
}
