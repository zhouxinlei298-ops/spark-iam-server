package com.github.sparkzxl.oauth.administration.shared.domain.model.bo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.util.List;
import lombok.Data;

/**
 * 角色资源聚合
 *
 * @author charles.zhou
 * @since 2020-12-01 14:06:31
 */
@Data
@ApiModel("角色资源聚合")
public class RoleResource {


    @ApiModelProperty("角色id")
    private Long roleId;

    @ApiModelProperty("菜单列表")
    private List<Long> menuIdList;

    @ApiModelProperty("API列表")
    private List<Long> apiIdList;

    @ApiModelProperty("菜单列表")
    private List<Long> buttonIdList;
}
