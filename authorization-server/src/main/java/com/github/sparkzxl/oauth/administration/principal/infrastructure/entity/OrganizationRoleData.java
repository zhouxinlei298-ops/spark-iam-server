package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo;

/**
 * 组织角色数据
 *
 * @author zhouxinlei
 * @since 2025-02-24 14:29:19
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "OrganizationRoleData对象", description = "组织角色数据")
public class OrganizationRoleData implements Serializable {

    private static final long serialVersionUID = -1031468934363698958L;
    @ApiModelProperty(value = "组织机构ID")
    private String id;

    @ApiModelProperty(value = "组织机构类型")
    private String type;

    @ApiModelProperty(value = "组织机构类型名称")
    private String typeName;

    @ApiModelProperty(value = "组织机构名称")
    private String name;

    @ApiModelProperty("角色集合")
    private List<RoleInfo> roleList;
}
