package org.apollo.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 重置用户密码对象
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
@ApiModel(value = "ResetUserPasswordDTO", description = "重置用户密码对象")
public class ResetUserPasswordDTO implements Serializable {

    private static final long serialVersionUID = -2199045237407288126L;
    @ApiModelProperty("用户id")
    @NotNull(message = "用户ID不能为空")
    private Long id;

    @ApiModelProperty("用户密码")
    @NotEmpty(message = "用户密码不能为空")
    private String password;


}
