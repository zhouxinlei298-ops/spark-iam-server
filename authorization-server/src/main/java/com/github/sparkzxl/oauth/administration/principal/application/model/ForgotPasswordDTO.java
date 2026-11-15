package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.fasterxml.jackson.annotation.JsonProperty;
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
    // A-14（2026-11-05）：WRITE_ONLY——请求体可绑定，@HttpRequestLog 的 Jackson 序列化不输出明文
    @JsonProperty(value = "password", access = JsonProperty.Access.WRITE_ONLY)
    private String password;

}
