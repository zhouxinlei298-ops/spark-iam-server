package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import lombok.Data;

/**
 * <p>
 * 登录用户手机号变更请求
 * </p>
 * <p>请求只包含待绑定目标和验证码；当前用户始终来自服务端认证上下文。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@Data
@ApiModel(value = "PhoneNumberChangeRequest", description = "登录用户手机号变更请求")
public class PhoneNumberChangeRequest implements Serializable {

    private static final long serialVersionUID = 1684672052384103912L;

    @ApiModelProperty(value = "待绑定手机号", required = true)
    @NotBlank(message = "待绑定手机号不能为空")
    private String phoneNumber;

    @ApiModelProperty(value = "短信验证码", required = true)
    @NotBlank(message = "短信验证码不能为空")
    @Pattern(regexp = "^\\d{6}$", message = "短信验证码必须是6位数字")
    private String code;
}
