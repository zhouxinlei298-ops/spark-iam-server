package com.github.sparkzxl.oauth.administration.shared.domain.model.attribute;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 扩展属性字段
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ExtendedAttributeField对象", description = "扩展属性字段")
public class ExtendedAttributeField implements Serializable {

    private static final long serialVersionUID = 841759618755897351L;
    @ApiModelProperty("字段格式类型")
    private String fieldType;

    @ApiModelProperty("字段code")
    private String fieldCode;

    @ApiModelProperty("字段名称")
    private String fieldName;

    @ApiModelProperty("属性值")
    private String fieldValue;

}
