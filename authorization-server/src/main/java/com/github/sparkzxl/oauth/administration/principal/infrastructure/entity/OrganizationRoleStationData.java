package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.OrganizationInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.StationInfo;

/**
 * 组织角色数据
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:29:19
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "OrganizationRoleData对象", description = "用户-组织-岗位-角色数据")
public class OrganizationRoleStationData implements Serializable {

    private static final long serialVersionUID = -7708805700510080078L;
    @ApiModelProperty(value = "组织机构")
    private OrganizationInfo organization;

    @ApiModelProperty("角色集合")
    private List<RoleInfo> roleList;

    @ApiModelProperty("岗位集合")
    private List<StationInfo> stationList;
}
