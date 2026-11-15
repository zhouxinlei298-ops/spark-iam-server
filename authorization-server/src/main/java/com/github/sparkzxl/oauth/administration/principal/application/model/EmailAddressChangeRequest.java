package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import lombok.Data;

/**
 * <p>
 * 登录用户邮箱变更请求
 * </p>
 * <p>请求只包含待绑定目标和验证码；当前用户始终来自服务端认证上下文。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@Data
@ApiModel(value = "EmailAddressChangeRequest", description = "登录用户邮箱变更请求")
public class EmailAddressChangeRequest implements Serializable {

    private static final long serialVersionUID = 4813096572186430922L;

    @ApiModelProperty(value = "待绑定邮箱", required = true)
    @NotBlank(message = "待绑定邮箱不能为空")
    private String email;

    @ApiModelProperty(value = "邮箱验证码", required = true)
    @NotBlank(message = "邮箱验证码不能为空")
    @Pattern(regexp = "^\\d{6}$", message = "邮箱验证码必须是6位数字")
    private String code;
}
