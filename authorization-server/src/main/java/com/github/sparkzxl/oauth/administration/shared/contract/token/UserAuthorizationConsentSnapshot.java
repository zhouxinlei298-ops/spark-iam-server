package com.github.sparkzxl.oauth.administration.shared.contract.token;

import java.io.Serializable;
import java.time.Instant;
import java.util.Set;

/**
 * 当前用户对某个客户端的授权同意快照。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-21 21:30:00
 */
public final class UserAuthorizationConsentSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String registeredClientId;
    private final String clientName;
    private final String tenantId;
    private final Set<String> authorizedScopes;
    private final Instant createdAt;
    private final Instant updatedAt;

    /**
     * UserAuthorizationConsentSnapshot构造器。
     *
     * @param registeredClientId registered客户端ID
     * @param clientName         客户端名称参数
     * @param tenantId           租户ID
     * @param authorizedScopes   authorized作用域参数
     * @param createdAt          创建时间
     * @param updatedAt          更新时间
     */
    public UserAuthorizationConsentSnapshot(String registeredClientId, String clientName, String tenantId,
                                            Set<String> authorizedScopes, Instant createdAt, Instant updatedAt) {
        this.registeredClientId = registeredClientId;
        this.clientName = clientName;
        this.tenantId = tenantId;
        this.authorizedScopes = authorizedScopes;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /**
     * 获取Registered客户端ID。
     *
     * @return 字符串结果
     */
    public String getRegisteredClientId() {
        return registeredClientId;
    }

    /**
     * 获取客户端名称。
     *
     * @return 字符串结果
     */
    public String getClientName() {
        return clientName;
    }

    /**
     * 获取租户ID。
     *
     * @return 字符串结果
     */
    public String getTenantId() {
        return tenantId;
    }

    /**
     * 获取Authorized作用域。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> getAuthorizedScopes() {
        return authorizedScopes;
    }

    /**
     * 获取Created时间。
     *
     * @return 处理结果
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * 获取Updated时间。
     *
     * @return 处理结果
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
