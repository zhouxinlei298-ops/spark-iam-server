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
 * 租户PasskeyRP配置保存命令
 * </p>
 * <p>
 * {@code rpId} 与 {@code origins} 只接受部署可信域派生范围内的值；服务端用与运行期相同的判定复核，
 * 越界一律返回 400。{@code version} 用于乐观锁，行不存在时可为空。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Getter
@Setter
@Accessors(chain = true)
@ApiModel(value = "TenantPasskeyRpConfigSaveCommand", description = "租户PasskeyRP配置保存命令")
public class TenantPasskeyRpConfigSaveCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("租户id")
    private String tenantId;

    @ApiModelProperty("是否启用 Passkey")
    private Boolean enabled;

    @ApiModelProperty("WebAuthn RP ID；必须落在部署可信域内")
    private String rpId;

    @ApiModelProperty("精确 origin 列表；必须落在部署可信域内且非空")
    private List<String> origins;

    @ApiModelProperty("乐观锁版本；行不存在时可为空")
    private Integer version;
}
