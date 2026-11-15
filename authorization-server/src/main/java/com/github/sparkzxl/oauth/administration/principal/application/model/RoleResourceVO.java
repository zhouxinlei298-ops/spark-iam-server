package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 角色资源显示层对象
 *
 * @author charles.zhou
 * @since 2020-12-01 14:21:38
 */
@Data
@ApiModel("角色资源显示层对象")
public class RoleResourceVO implements Serializable {

    private static final long serialVersionUID = -4613723857503850308L;
    @ApiModelProperty("角色id")
    private Long roleId;

    @ApiModelProperty("菜单tree")
    private List<MenuInfoTree> treeList;

    @ApiModelProperty("菜单列表")
    private List<Long> menuIdList;

    @ApiModelProperty("API列表")
    private List<Long> apiIdList;

    @ApiModelProperty("菜单列表")
    private List<Long> buttonIdList;
}
