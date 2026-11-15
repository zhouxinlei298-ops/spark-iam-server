package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Station;

/**
 * <p>
 * 账号组织绑定数据
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-19
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "UserOrganizationData对象", description = "账号组织绑定数据")
public class UserOrganizationData implements Serializable {

    private static final long serialVersionUID = -69259945493646990L;
    @ApiModelProperty(value = "组织机构ID")
    private String id;

    @ApiModelProperty(value = "组织机构类型")
    private String type;

    @ApiModelProperty(value = "组织机构类型名称")
    private String typeName;

    @ApiModelProperty(value = "组织机构名称")
    private String name;

    @ApiModelProperty("角色集合")
    private List<Role> roleList;

    @ApiModelProperty("岗位集合")
    private List<Station> stationList;
}
