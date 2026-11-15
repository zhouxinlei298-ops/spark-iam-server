package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

/**
 * 菜单节点信息
 *
 * @author zhouxinlei
 * @since 2024-07-23 16:15:39
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "MenuNode对象", description = "菜单节点信息")
public class MenuNode implements Serializable {

    private static final long serialVersionUID = -4880636533014952261L;
    @ApiModelProperty("排序号")
    protected Integer sort;
    @ApiModelProperty(value = "菜单编码")
    private String code;
    @ApiModelProperty(value = "菜单名称")
    private String label;
    @ApiModelProperty("菜单类型（PC,H5）")
    private String type;
    @ApiModelProperty(value = "菜单图标")
    private String icon;
    @ApiModelProperty(value = "菜单路径")
    private String path;
    @ApiModelProperty("菜单位置（left:左侧，top:顶部，right:右侧）")
    private String position;
    @ApiModelProperty("菜单动作")
    private String action;
    @ApiModelProperty(value = "菜单是否可见")
    private Boolean hidden;

    @ApiModelProperty(value = "子菜单列表")
    private List<MenuNode> children;

    @ApiModelProperty(value = "菜单资源")
    private List<ResourceNode> apiList;

    @ApiModelProperty(value = "按钮列表")
    private List<ResourceNode> buttonList;

    /**
     * 资源节点。
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    @NoArgsConstructor
    @Data
    public static class ResourceNode implements Serializable {

        private static final long serialVersionUID = -7188448855005807793L;
        @ApiModelProperty("编码")
        private String code;

        @ApiModelProperty("名称")
        private String name;

        @ApiModelProperty("资源类型(button:按钮,api:接口)")
        private String type;

        @ApiModelProperty("资源路径")
        private String path;

        @ApiModelProperty("描述")
        private String describe;

    }

}
