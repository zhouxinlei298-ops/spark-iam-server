package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 角色属性更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "RoleAttributeUpdateDTO", description = "角色属性更新对象")
public class RoleAttributeUpdateDTO implements Serializable {

    private static final long serialVersionUID = -4962413687465425717L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "角色id", example = "1")
    private Long roleId;

    @ApiModelProperty(value = "字段格式类型")
    private String fieldType;

    @ApiModelProperty(value = "字段code")
    private String fieldCode;

    @ApiModelProperty(value = "字段名称")
    private String fieldName;

    @ApiModelProperty(value = "属性值")
    private String fieldValue;

}
