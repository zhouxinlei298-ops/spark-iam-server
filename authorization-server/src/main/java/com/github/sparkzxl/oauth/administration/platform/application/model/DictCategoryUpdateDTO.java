package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 数据字典类别更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-01-26
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "DictCategoryUpdateDTO", description = "数据字典类别更新对象")
public class DictCategoryUpdateDTO implements Serializable {

    private static final long serialVersionUID = -2790646214004537611L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty("类型：(system:系统配置,business:业务配置)")
    private String type;

    @ApiModelProperty("编码")
    private String code;

    @ApiModelProperty(value = "名称")
    private String name;

    @ApiModelProperty(value = "描述")
    private String describe;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

}
