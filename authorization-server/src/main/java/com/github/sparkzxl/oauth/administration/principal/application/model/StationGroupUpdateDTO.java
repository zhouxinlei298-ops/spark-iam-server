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
 * 岗位组更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-17
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "StationGroupUpdateDTO", description = "岗位组更新对象")
public class StationGroupUpdateDTO implements Serializable {

    private static final long serialVersionUID = 448657148487022363L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @NotNull(message = "主键ID不能为空")
    private Long id;

    @ApiModelProperty(value = "编码")
    @NotEmpty(message = "编码不能为空")
    private String code;

    @ApiModelProperty(value = "名称")
    @NotEmpty(message = "名称不能为空")
    private String name;

    @ApiModelProperty(value = "排序")
    @NotNull(message = "排序不能为空")
    private Integer sort;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    @NotNull(message = "状态不能为空")
    private Boolean status;

    @ApiModelProperty(value = "描述")
    private String describe;

}
