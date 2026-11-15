package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.fasterxml.jackson.annotation.JsonProperty;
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
@ApiModel(value = "UserResetPasswordDTO", description = "重置用户密码对象")
public class UserResetPasswordDTO implements Serializable {

    private static final long serialVersionUID = -2199045237407288126L;
    @ApiModelProperty("用户id")
    @NotNull(message = "用户ID不能为空")
    private Long id;

    @ApiModelProperty("用户密码")
    @NotEmpty(message = "用户密码不能为空")
    // A-14（2026-11-05）：WRITE_ONLY——请求体可绑定，@HttpRequestLog 的 Jackson 序列化不输出明文
    @JsonProperty(value = "password", access = JsonProperty.Access.WRITE_ONLY)
    private String password;


}
