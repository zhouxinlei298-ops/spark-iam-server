package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import lombok.Data;

/**
 * <p>
 * 登录用户手机号变更验证码发送请求
 * </p>
 * <p>自服务请求不包含用户 ID、租户 ID等主体字段，服务端只信任登录上下文。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@Data
@ApiModel(value = "PhoneNumberChangeCodeRequest", description = "登录用户手机号变更验证码发送请求")
public class PhoneNumberChangeCodeRequest implements Serializable {

    private static final long serialVersionUID = 7586489201734412909L;

    @ApiModelProperty(value = "待绑定手机号", required = true)
    @NotBlank(message = "待绑定手机号不能为空")
    private String phoneNumber;
}
