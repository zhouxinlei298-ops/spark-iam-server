package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO;

/**
 * <p>
 * 菜单更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "MenuUpdateDTO", description = "菜单更新对象")
public class MenuUpdateDTO extends CustomDTO<Long> implements Serializable {

    private static final long serialVersionUID = -694664252779092689L;
    @ApiModelProperty(value = "菜单编码")
    @NotEmpty(message = "菜单编码不能为空")
    private String code;

    @ApiModelProperty(value = "菜单标题")
    @NotEmpty(message = "菜单标题不能为空")
    @OptLogParam("label")
    private String label;

    @ApiModelProperty(value = "父级菜单ID", example = "1")
    @NotNull(message = "父级菜单不能为空")
    private Long parentId;

    @ApiModelProperty("菜单类型（PC,H5）")
    private String type;

    @ApiModelProperty(value = "菜单是否可见")
    private Boolean hidden;

    @ApiModelProperty(value = "菜单图标")
    private String icon;

    @ApiModelProperty(value = "菜单路径")
    private String path;

    @ApiModelProperty("菜单位置（left:左侧，top:顶部，right:右侧）")
    @NotEmpty(message = "菜单位置不能为空")
    private String position;

    @ApiModelProperty("菜单动作")
    private String action;

    @ApiModelProperty(value = "描述")
    private String describe;

    @ApiModelProperty(value = "排序", example = "1")
    private Integer sort;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

}
