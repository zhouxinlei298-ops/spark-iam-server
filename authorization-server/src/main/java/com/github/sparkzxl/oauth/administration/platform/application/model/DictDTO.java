package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 字典项DTO对象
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
@ApiModel(value = "DictDTO", description = "字典项DTO对象")
public class DictDTO implements Serializable {

    private static final long serialVersionUID = -473933784763507306L;
    @ApiModelProperty(value = "主键", example = "1")
    private Long id;

    @ApiModelProperty(value = "父级id")
    private String parentId;

    @ApiModelProperty(value = "字典类别")
    private String dataType;

    @ApiModelProperty(value = "数据标签，多个标签|分割")
    private String dataTags;

    @ApiModelProperty(value = "数据编码")
    private String dataCode;

    @ApiModelProperty(value = "数据名称")
    private String dataName;

    @ApiModelProperty(value = "数据值")
    private String dataValue;

    @ApiModelProperty(value = "通用标准代码")
    private String universalStandardCode;

    @ApiModelProperty(value = "备注")
    private String remark;

    @ApiModelProperty(value = "排序", example = "1")
    private Integer sort;

    @ApiModelProperty(value = "状态（0：禁用，1：启用）")
    private Boolean status;
}
