package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationRoleStationData;

/**
 * RBAC0基本模型(用户-角色-权限模型)数据
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:26:03
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "RBAC1数据对象", description = "角色分层模型(用户-组织-角色-权限模型)")
public class RBAC2Data implements Serializable {

    private static final long serialVersionUID = 3048391628714697575L;
    @ApiModelProperty("当前组织信息")
    private OrganizationRoleStationData data;

    @ApiModelProperty("组织信息集合")
    private List<OrganizationRoleStationData> dataList;


}
