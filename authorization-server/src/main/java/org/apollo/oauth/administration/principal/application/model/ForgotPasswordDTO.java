package org.apollo.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotEmpty;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * <p>
 * 忘记密码修改对象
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
@ApiModel(value = "ForgotPasswordDTO", description = "忘记密码修改对象")
public class ForgotPasswordDTO implements Serializable {

    private static final long serialVersionUID = 1797471260370421120L;
    @ApiModelProperty("手机号")
    @NotEmpty(message = "手机号不能为空")
    private String phoneNumber;

    @ApiModelProperty("手机验证码")
    @NotEmpty(message = "验证码不能为空")
    private String verificationCode;

    @ApiModelProperty("用户密码")
    @NotEmpty(message = "密码不能为空")
    private String password;

}
