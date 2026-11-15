package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 资源信息更新对象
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
@ApiModel(value = "ResourceUpdateDTO", description = "资源信息更新对象")
public class ResourceUpdateDTO implements Serializable {

    private static final long serialVersionUID = 850299083596285200L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @NotNull(message = "资源ID不能为空")
    private Long id;

    @ApiModelProperty(value = "编码")
    @NotEmpty(message = "编码不能为空")
    private String code;

    @ApiModelProperty(value = "名称")
    @NotEmpty(message = "名称不能为空")
    @OptLogParam("name")
    private String name;

    @ApiModelProperty("资源类型(button:按钮,api:接口)")
    @NotEmpty(message = "资源类型不能为空")
    private String type;

    @ApiModelProperty(value = "菜单ID", example = "1")
    @NotNull(message = "菜单ID不能为空")
    private Long menuId;

    @ApiModelProperty(value = "资源路径")
    private String path;

    @ApiModelProperty(value = "描述")
    private String describe;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

}
