package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.io.Serializable;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;

/**
 * OAuth 客户端请求上下文快照。
 *
 * <p>此快照只描述客户端归属的上下文，不承载 redirect URI、scope、凭证或授权策略；
 * 这些协议字段必须由 {@link RegisteredClientSnapshot} 在协议校验阶段重新读取和验证。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-28
 */
public final class OAuthClientContextSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    private final ApplicationId clientId;
    private final TenantId tenantId;

    /**
     * OAuthClientContextSnapshot构造器。
     *
     * @param clientId 客户端ID
     * @param tenantId 租户ID
     */
    public OAuthClientContextSnapshot(ApplicationId clientId, TenantId tenantId) {
        if (clientId == null || tenantId == null) {
            throw new IllegalArgumentException("clientId and tenantId are required");
        }
        this.clientId = clientId;
        this.tenantId = tenantId;
    }

    /**
     * 获取客户端ID。
     *
     * @return 处理结果
     */
    public ApplicationId getClientId() {
        return clientId;
    }

    /**
     * 获取租户ID。
     *
     * @return 处理结果
     */
    public TenantId getTenantId() {
        return tenantId;
    }
}
