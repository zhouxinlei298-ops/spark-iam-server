package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.Set;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotBlank;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用菜单资源保存对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-05-14
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ApplicationResourceSaveDTO", description = "应用菜单资源保存对象")
public class ApplicationResourceSaveDTO implements Serializable {

    private static final long serialVersionUID = 5605672727323597006L;
    @NotEmpty(message = "应用ID不能为空")
    @ApiModelProperty("应用ID")
    private String appId;

    @NotBlank(message = "菜单类型不能为空")
    @ApiModelProperty("菜单类型")
    private String menuType;

    @ApiModelProperty("资源id列表")
    private Set<Long> resourceIds;

    @ApiModelProperty("菜单id列表")
    private Set<Long> menuIds;

}
