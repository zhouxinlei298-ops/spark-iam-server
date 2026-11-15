package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationRoleStationDTO;

/**
 * RBAC2角色限制模型(用户-组织-岗位-角色-权限模型)
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:26:03
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "RBAC2DTO对象", description = "RBAC2角色限制模型(用户-组织-岗位-角色-权限模型)")
public class RBAC2DTO implements Serializable {

    private static final long serialVersionUID = 2575099372748897068L;
    @ApiModelProperty("数据集合")
    private List<OrganizationRoleStationDTO> dataList;

}
