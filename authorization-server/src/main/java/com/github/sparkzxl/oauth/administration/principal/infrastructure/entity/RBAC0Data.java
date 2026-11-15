package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.EnterpriseInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.OrganizationInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.StationInfo;

/**
 * RBAC0基本模型(用户-角色-权限模型)数据
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:26:03
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "RBAC0数据对象", description = "RBAC0基本模型(用户-角色-权限模型)")
public class RBAC0Data implements Serializable {

    private static final long serialVersionUID = 4003492965185132072L;
    @ApiModelProperty("组织信息")
    private OrganizationInfo organization;

    @ApiModelProperty("组织信息")
    private EnterpriseInfo enterprise;

    @ApiModelProperty("角色集合")
    private List<RoleInfo> roleList;

    @ApiModelProperty("岗位集合")
    private List<StationInfo> stationList;


}
