package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 权限模型数据信息
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:32:42
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "RBACData对象", description = "权限模型数据信息")
public class RBACData implements Serializable {

    private static final long serialVersionUID = 3761856461833188430L;
    @ApiModelProperty("权限模型")
    private String rbacModel;

    @ApiModelProperty("权限模型名称")
    private String rbacModelName;

    @ApiModelProperty("RBAC0数据")
    private RBAC0Data rbac0;

    @ApiModelProperty("RBAC1数据")
    private RBAC1Data rbac1;

    @ApiModelProperty("RBAC1数据")
    private RBAC2Data rbac2;

}
