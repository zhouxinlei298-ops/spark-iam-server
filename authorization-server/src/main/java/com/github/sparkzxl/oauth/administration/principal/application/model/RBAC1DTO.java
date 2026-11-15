package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * RBAC0基本模型(用户-角色-权限模型)数据
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:26:03
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "RBAC1DTO对象", description = "角色分层模型(用户-组织-角色-权限模型)")
public class RBAC1DTO implements Serializable {

    private static final long serialVersionUID = -5028507812382128912L;
    @ApiModelProperty(value = "组织机构ID")
    private List<Long> organizationIdList;

    @ApiModelProperty("角色ID集合")
    private List<Long> roleIdList;

}
