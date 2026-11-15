package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;

/**
 * 应用菜单资源VO对象
 *
 * @author zhouxinlei
 * @since 2024-05-14 10:36:24
 */
@Data
@ApiModel(value = "ApplicationResourceVO对象", description = "应用菜单资源VO对象")
public class ApplicationResourceVO implements Serializable {

    private static final long serialVersionUID = -2803147300975691721L;
    @ApiModelProperty("应用ID")
    private String appId;

    @ApiModelProperty("菜单tree")
    private List<MenuInfoTree> treeList;

    @ApiModelProperty("菜单列表")
    private List<Long> menuIdList;

    @ApiModelProperty("API列表")
    private List<Long> apiIdList;

    @ApiModelProperty("菜单列表")
    private List<Long> buttonIdList;
}
