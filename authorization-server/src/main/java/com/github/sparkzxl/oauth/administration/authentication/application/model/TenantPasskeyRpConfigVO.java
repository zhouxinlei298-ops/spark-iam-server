package com.github.sparkzxl.oauth.administration.authentication.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户PasskeyRP配置视图
 * </p>
 * <p>
 * {@code allowedRpIds}/{@code allowedOrigins} 是服务端从部署可信域派生的候选值，页面只能在其中选择，
 * 不允许自由输入域名。{@code rpIdLocked} 为 true 表示该租户已有 ACTIVE 凭据，禁止修改 {@code rp_id}。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantPasskeyRpConfigVO", description = "租户PasskeyRP配置视图")
public class TenantPasskeyRpConfigVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("租户id")
    private String tenantId;

    @ApiModelProperty("租户名称")
    private String tenantName;

    @ApiModelProperty("是否启用 Passkey")
    private Boolean enabled;

    @ApiModelProperty("WebAuthn RP ID")
    private String rpId;

    @ApiModelProperty("精确 origin 列表")
    private List<String> origins;

    @ApiModelProperty("乐观锁版本")
    private Integer version;

    @ApiModelProperty("是否禁止修改 rp_id（存在生效凭据时为 true）")
    private Boolean rpIdLocked;

    @ApiModelProperty("部署可信域派生的可选 rp_id 候选值")
    private List<String> allowedRpIds;

    @ApiModelProperty("部署可信域派生的可选 origin 候选值")
    private List<String> allowedOrigins;
}
