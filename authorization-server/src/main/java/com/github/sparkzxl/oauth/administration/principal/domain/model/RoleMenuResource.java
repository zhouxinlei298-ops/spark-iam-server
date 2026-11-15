package com.github.sparkzxl.oauth.administration.principal.domain.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Menu;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;

/**
 * 角色菜单资源聚合
 *
 * @author charles.zhou
 * @since 2020-12-01 14:06:31
 */
@Data
@ApiModel("角色菜单资源聚合")
public class RoleMenuResource implements Serializable {

    private static final long serialVersionUID = 1830608790826034920L;
    @ApiModelProperty("角色id")
    private Long roleId;

    @ApiModelProperty("菜单ID列表")
    private List<Long> menuIdList;

    @ApiModelProperty("菜单列表")
    private List<Menu> menuList;

    @ApiModelProperty("资源ID列表")
    private List<Long> resourceIdList;

    @ApiModelProperty("资源列表")
    private List<Resource> resourceList;
}
