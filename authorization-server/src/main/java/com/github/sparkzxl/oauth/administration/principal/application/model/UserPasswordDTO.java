package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 用户密码修改对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-02-14
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "UserPasswordDTO", description = "用户密码修改对象")
public class UserPasswordDTO implements Serializable {

    private static final long serialVersionUID = -2508659437554185228L;
    @ApiModelProperty("用户id")
    @NotNull(message = "用户ID不能为空")
    private Long id;

    @ApiModelProperty("原始密码")
    @NotEmpty(message = "原始密码不能为空")
    private String originalPassword;

    @ApiModelProperty("用户密码")
    @NotEmpty(message = "用户密码不能为空")
    private String password;


}
