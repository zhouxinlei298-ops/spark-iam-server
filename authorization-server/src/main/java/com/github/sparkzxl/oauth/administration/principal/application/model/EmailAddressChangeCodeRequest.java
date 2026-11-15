package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import lombok.Data;

/**
 * <p>
 * 登录用户邮箱变更验证码发送请求
 * </p>
 * <p>自服务请求不包含用户 ID、租户 ID等主体字段，服务端只信任登录上下文。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@Data
@ApiModel(value = "EmailAddressChangeCodeRequest", description = "登录用户邮箱变更验证码发送请求")
public class EmailAddressChangeCodeRequest implements Serializable {

    private static final long serialVersionUID = 894215730648193475L;

    @ApiModelProperty(value = "待绑定邮箱", required = true)
    @NotBlank(message = "待绑定邮箱不能为空")
    private String email;
}
