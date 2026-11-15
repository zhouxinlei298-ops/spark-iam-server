package com.github.sparkzxl.oauth.administration.platform.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 字典项保存对象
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
@ApiModel(value = "DictSaveDTO", description = "字典项保存对象")
public class DictSaveDTO implements Serializable {

    private static final long serialVersionUID = -4037051678957080954L;
    @ApiModelProperty(value = "父级id")
    private String parentId;

    @ApiModelProperty(value = "字典类别")
    @NotEmpty(message = "字典类别不能为空")
    private String dataType;

    @ApiModelProperty(value = "数据标签，多个标签|分割")
    private String dataTags;

    @ApiModelProperty(value = "数据编码")
    @NotEmpty(message = "数据编码不能为空")
    private String dataCode;

    @ApiModelProperty(value = "数据名称")
    @NotEmpty(message = "数据名称不能为空")
    private String dataName;

    @ApiModelProperty(value = "数据值")
    @NotEmpty(message = "数据值不能为空")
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
