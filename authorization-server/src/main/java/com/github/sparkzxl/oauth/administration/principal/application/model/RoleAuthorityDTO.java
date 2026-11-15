package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 角色资源DTO对象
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
@ApiModel(value = "RoleAuthorityDTO", description = "角色资源DTO对象")
public class RoleAuthorityDTO implements Serializable {

    private static final long serialVersionUID = 8318647376042214533L;
    @ApiModelProperty(value = "主键", example = "1")
    private Long id;

    @ApiModelProperty(value = "资源id(菜单id)", example = "1")
    private Long authorityId;

    @ApiModelProperty(value = "权限类型MENU:菜单;RESOURCE:资源")
    private String authorityType;

    @ApiModelProperty(value = "角色id", example = "1")
    private Long roleId;

}
