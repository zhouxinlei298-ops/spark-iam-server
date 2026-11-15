package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 数据字典类别保存对象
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
@ApiModel(value = "DictCategorySaveDTO", description = "数据字典类别保存对象")
public class DictCategorySaveDTO implements Serializable {

    private static final long serialVersionUID = 1149030402348409971L;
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
