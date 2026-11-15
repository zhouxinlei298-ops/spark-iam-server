package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 用户组保存对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-16
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "UserGroupSaveDTO", description = "用户组保存对象")
public class UserGroupSaveDTO implements Serializable {

    private static final long serialVersionUID = -8845654756645865875L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "用户组编码")
    @NotEmpty(message = "用户组编码不能为空")
    private String groupCode;

    @ApiModelProperty(value = "用户组名称")
    @NotEmpty(message = "用户组名称不能为空")
    private String groupName;

    @ApiModelProperty(value = "状态 0禁用,1启用")
    private Boolean status;

}
