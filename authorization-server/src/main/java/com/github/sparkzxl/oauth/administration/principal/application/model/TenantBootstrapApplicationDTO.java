package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;

import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 新租户应用初始化参数。
 *
 * <p>访问地址必须由调用方按目标环境提供，内置模板不再保留环境地址。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "TenantBootstrapApplicationDTO", description = "新租户应用初始化参数")
public class TenantBootstrapApplicationDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("应用类型，必须与模板一一对应")
    @NotBlank
    @Size(max = 32)
    private String appType;

    @ApiModelProperty("应用名称，由用户填写")
    @NotBlank
    @Size(max = 100)
    private String appName;

    @ApiModelProperty("应用访问地址")
    @NotBlank
    @Size(max = 500)
    @Pattern(regexp = "^https?://.+", message = "应用地址必须使用HTTP或HTTPS")
    private String appUrl;
    @Size(max = 500)
    private String describe;

    @NotBlank
    @Size(max = 4000)
    private String redirectUri;

    @NotBlank
    @Size(max = 4000)
    private String logoutRedirectUri;
}
