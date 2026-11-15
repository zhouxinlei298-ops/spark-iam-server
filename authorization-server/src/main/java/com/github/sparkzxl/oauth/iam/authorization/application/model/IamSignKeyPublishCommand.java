package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import lombok.Data;

/**
 * <p>
 * 发布签名密钥命令。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Data
@ApiModel(value = "IamSignKeyPublishCommand", description = "发布预置签名密钥命令")
public class IamSignKeyPublishCommand implements Serializable {
    private static final long serialVersionUID = 1L;
    @NotBlank
    @Pattern(regexp = "[A-Za-z0-9._-]{1,128}")
    @ApiModelProperty(value = "私钥 JWK 的 kid", required = true)
    private String keyId;
    @NotBlank
    @Pattern(regexp = "[A-Za-z0-9._-]{1,128}")
    @ApiModelProperty(value = "稳定原因码", required = true)
    private String reasonCode;
    @NotBlank
    @ApiModelProperty(value = "单个私有签名 JWK；不得包含文件路径", required = true)
    private String privateJwk;
}
