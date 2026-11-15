package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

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
public class OrganizationRoleStationDTO implements Serializable {

    private static final long serialVersionUID = 3740412688125544899L;
    @ApiModelProperty(value = "组织机构")
    private Long organizationId;

    @ApiModelProperty("角色集合")
    private List<Long> roleIdList;

    @ApiModelProperty("岗位集合")
    private List<Long> stationIdList;
}
