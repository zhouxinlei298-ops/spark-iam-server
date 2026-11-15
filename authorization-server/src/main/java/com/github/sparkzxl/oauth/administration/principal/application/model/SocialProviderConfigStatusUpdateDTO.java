package com.github.sparkzxl.oauth.administration.principal.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import javax.validation.constraints.NotNull;
import lombok.Data;

/**
 * 社交供应商配置启停请求。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Data
@ApiModel(value = "SocialProviderConfigStatusUpdateDTO", description = "社交供应商配置启停请求")
public class SocialProviderConfigStatusUpdateDTO implements Serializable {

    private static final long serialVersionUID = 7818220816737435851L;

    @NotNull(message = "状态不能为空")
    @ApiModelProperty(value = "状态：false-禁用，true-启用", required = true)
    private Boolean status;
}
