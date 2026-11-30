package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.github.sparkzxl.core.tree.TreeNode;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.Map;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;


/**
 * 菜单基本信息
 *
 * @author charles.zhou
 * @since 2020-08-17 11:39:25
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class MenuInfoTree extends TreeNode<MenuInfoTree, Long> implements Serializable {

    private static final long serialVersionUID = -4835799332085877578L;
    @ApiModelProperty(value = "customData", name = "扩展数据")
    private Map<String, Object> customData;
    @ApiModelProperty(value = "菜单编码")
    private String code;

    @ApiModelProperty("菜单类型（PC,H5）")
    private String type;

    @ApiModelProperty("菜单类型名称")
    private String typeName;

    @ApiModelProperty(value = "菜单图标")
    private String icon;

    @ApiModelProperty(value = "菜单路径")
    private String path;

    @ApiModelProperty("菜单位置（left:左侧，top:顶部，right:右侧）")
    private String position;

    @ApiModelProperty("菜单位置名称")
    private String positionName;

    @ApiModelProperty("菜单动作")
    private String action;

    @ApiModelProperty(value = "菜单是否可见")
    private boolean hidden;

    @ApiModelProperty(value = "菜单资源")
    private List<Resource> apiList;

    @ApiModelProperty(value = "按钮列表")
    private List<Resource> buttonList;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

}
