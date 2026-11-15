package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 组织类别更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-10
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "OrganizationGroupUpdateDTO", description = "组织类别更新对象")
public class OrganizationGroupUpdateDTO implements Serializable {

    private static final long serialVersionUID = 1819430863273593518L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @NotNull(message = "主键ID不能为空")
    private Long id;

    @ApiModelProperty(value = "编码")
    @NotEmpty(message = "编码不能为空")
    private String code;

    @ApiModelProperty(value = "名称")
    @NotEmpty(message = "名称不能为空")
    private String name;

    @ApiModelProperty(value = "结构类型（0:无层级，1:一级结构，2:二级结构，-1:树形结构）")
    @NotEmpty(message = "结构类型不能为空")
    private String type;

    @ApiModelProperty(value = "排序")
    @NotNull(message = "排序不能为空")
    private Integer sort;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    @NotNull(message = "状态不能为空")
    private Boolean status;

    @ApiModelProperty(value = "描述")
    private String describe;

}
