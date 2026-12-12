package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.Set;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 角色资源保存对象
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
@ApiModel(value = "RoleAuthoritySaveDTO", description = "角色资源保存对象")
public class RoleAuthoritySaveDTO implements Serializable {

    private static final long serialVersionUID = -4086791338022191358L;
    @NotNull(message = "角色不能为空")
    @ApiModelProperty("角色id")
    private Long roleId;

    @NotBlank(message = "菜单类型不能为空")
    @ApiModelProperty("菜单类型（PC,H5）")
    private String menuType;

    @ApiModelProperty("资源id列表")
    private Set<Long> resourceIds;

    @ApiModelProperty("菜单id列表")
    private Set<Long> menuIds;

}
