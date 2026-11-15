package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import lombok.Data;

/**
 * <p>
 * 签名密钥状态变更命令。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Data
@ApiModel(value = "IamSignKeyLifecycleCommand", description = "签名密钥状态变更命令")
public class IamSignKeyLifecycleCommand implements Serializable {
    private static final long serialVersionUID = 1L;
    @NotNull
    @ApiModelProperty(value = "状态乐观锁版本", required = true)
    private Integer stateVersion;
    @NotBlank
    @Pattern(regexp = "[A-Za-z0-9._-]{1,128}")
    @ApiModelProperty(value = "稳定原因码", required = true)
    private String reasonCode;
}
