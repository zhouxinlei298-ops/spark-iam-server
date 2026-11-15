package com.github.sparkzxl.oauth.administration.shared.domain.model.attribute;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 扩展属性
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-18
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "ExtendedAttribute对象", description = "扩展属性")
public class ExtendedAttribute implements Serializable {

    private static final long serialVersionUID = -4030284219862804096L;

    @ApiModelProperty("所属对象ID")
    private Long ownerId;

    @ApiModelProperty("字段列表")
    private List<ExtendedAttributeField> fieldList;

}
