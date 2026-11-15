package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 资源信息DTO对象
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
@ApiModel(value = "ResourceDTO", description = "资源信息DTO对象")
public class ResourceDTO implements Serializable {

    private static final long serialVersionUID = -6450954794251114139L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "编码")
    private String code;

    @ApiModelProperty(value = "名称")
    private String name;

    @ApiModelProperty("资源类型(button:按钮,api:接口)")
    private String type;

    @ApiModelProperty(value = "菜单ID", example = "1")
    private Long menuId;

    @ApiModelProperty("菜单ID列表")
    private List<Long> menuIdList;

    @ApiModelProperty(value = "资源路径")
    private String path;

    @ApiModelProperty(value = "描述")
    private String describe;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

}
