package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 权限模型保存信息
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:32:42
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "RBACDTO对象", description = "权限模型保存信息")
public class RBACDTO implements Serializable {

    private static final long serialVersionUID = 8233711345033334346L;
    @ApiModelProperty("RBAC0数据")
    private RBAC0DTO rbac0;

    @ApiModelProperty("RBAC1数据")
    private RBAC1DTO rbac1;

    @ApiModelProperty("RBAC1数据")
    private RBAC2DTO rbac2;

}
