package com.github.sparkzxl.oauth.administration.oauth.application.model;

import com.github.sparkzxl.log.annotation.OptLogParam;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用安全策略更新对象
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "ApplicationSecurityPolicyUpdateDTO", description = "应用安全策略更新对象")
public class ApplicationSecurityPolicyUpdateDTO implements Serializable {


    private static final long serialVersionUID = 1L;
    @ApiModelProperty(value = "主键ID", example = "1")
    private Long id;

    @ApiModelProperty(value = "应用ID")
    @OptLogParam("appId")
    private String appId;

    @ApiModelProperty(value = "客户端认证最大失败次数", example = "5")
    private Integer clientAuthMaxAttempts;

    @ApiModelProperty(value = "资源拥有者凭据认证最大失败次数", example = "5")
    private Integer credentialAuthMaxAttempts;

    @ApiModelProperty(value = "认证失败统计窗口(秒)", example = "900")
    private Integer attemptWindowSeconds;

    @ApiModelProperty(value = "锁定时长(秒)", example = "1")
    private Integer lockDurationSeconds;

    @ApiModelProperty(value = "IP白名单，CIDR JSON数组", example = "[\"192.0.2.0/24\"]")
    private String ipAllowlist;

    @ApiModelProperty(value = "IP黑名单，CIDR JSON数组", example = "[\"198.51.100.0/24\"]")
    private String ipBlocklist;

}
