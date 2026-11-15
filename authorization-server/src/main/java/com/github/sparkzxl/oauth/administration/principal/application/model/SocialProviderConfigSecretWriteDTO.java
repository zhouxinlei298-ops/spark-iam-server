package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * 社交提供方配置密钥写入数据传输对象。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@ToString(exclude = "clientSecret")
@EqualsAndHashCode
@ApiModel(value = "SocialProviderConfigSecretWriteDTO", description = "社交供应商配置密钥写入对象")
public class SocialProviderConfigSecretWriteDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "客户端密钥不能为空")
    @Size(max = 4096, message = "客户端密钥长度不能超过4096")
    @ApiModelProperty(value = "第三方客户端密钥，仅用于写入密钥存储", required = true)
    private String clientSecret;
}
