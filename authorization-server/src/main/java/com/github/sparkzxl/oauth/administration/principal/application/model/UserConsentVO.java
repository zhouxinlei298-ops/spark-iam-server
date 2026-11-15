package com.github.sparkzxl.oauth.administration.principal.application.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 用户同意展示对象。
 *
 * @author zhouxinlei
 * @since 2026-08-29
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "UserConsentVO", description = "用户协议同意记录")
public class UserConsentVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("记录ID")
    private Long id;

    @ApiModelProperty("租户ID")
    private String tenantId;

    @ApiModelProperty("用户ID")
    private Long userId;

    @ApiModelProperty("协议版本")
    private String termsVersion;

    @ApiModelProperty("同意时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime acceptedAt;
}
