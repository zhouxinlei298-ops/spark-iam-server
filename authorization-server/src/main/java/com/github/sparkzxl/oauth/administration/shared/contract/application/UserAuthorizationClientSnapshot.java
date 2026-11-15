package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.io.Serializable;
import org.apache.commons.lang3.StringUtils;

/**
 * 用户授权目标展示快照。
 *
 * <p>只包含用户授权列表和撤销授权所需字段，不暴露协议凭证、redirect URI 或授权策略。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
public final class UserAuthorizationClientSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String registeredClientId;
    private final String clientName;
    private final String tenantId;

    /**
     * 创建用户授权目标展示快照
     *
     * @param registeredClientId OAuth client ID
     * @param clientName         客户端展示名称
     * @param tenantId           租户 ID
     * @throws IllegalArgumentException 任一字段为空时抛出
     */
    public UserAuthorizationClientSnapshot(String registeredClientId, String clientName, String tenantId) {
        if (StringUtils.isBlank(registeredClientId) || StringUtils.isBlank(clientName)
                || StringUtils.isBlank(tenantId)) {
            throw new IllegalArgumentException(
                    "registeredClientId, clientName and tenantId are required");
        }
        this.registeredClientId = registeredClientId;
        this.clientName = clientName;
        this.tenantId = tenantId;
    }

    /**
     * 获取 OAuth client ID
     *
     * @return OAuth client ID
     */
    public String getRegisteredClientId() {
        return registeredClientId;
    }

    /**
     * 获取客户端展示名称
     *
     * @return 客户端展示名称
     */
    public String getClientName() {
        return clientName;
    }

    /**
     * 获取租户 ID
     *
     * @return 租户 ID
     */
    public String getTenantId() {
        return tenantId;
    }
}
