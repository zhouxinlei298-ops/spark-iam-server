package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import com.github.sparkzxl.iam.social.provider.SocialLoginProvider;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;

/**
 * 授权子域内部使用的社交提供者富快照。
 *
 * <p>由 {@link com.github.sparkzxl.oauth.iam.authorization.domain.repository.AuthorizationSocialProviderFacade}
 * 返回，包含已解析密钥并构建好的 {@link SocialLoginProvider}（含 OAuth 端点、实际密钥）、
 * 租户标识和允许的 Scope 集合。可直接用于发起 OAuth2 授权流程和授权交互决策。</p>
 *
 * <p>与 {@link com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderSnapshot}
 * 的区别：本快照的 provider metadata 中包含密钥明文，后者只包含密钥引用名。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class AuthorizationSocialProviderSnapshot {

    /**
     * 租户标识
     */
    private final TenantId tenantId;
    /**
     * 该提供者配置允许的 Scope 集合，用于授权决策
     */
    private final Set<String> allowedScopes;
    /**
     * 密钥已解析、端点已构建的社交登录提供者
     */
    private final SocialLoginProvider provider;

    /**
     * AuthorizationSocialProviderSnapshot构造器。
     *
     * @param tenantId      租户ID
     * @param allowedScopes 允许作用域参数
     * @param provider      提供方参数
     */
    public AuthorizationSocialProviderSnapshot(TenantId tenantId, Set<String> allowedScopes,
                                               SocialLoginProvider provider) {
        if (tenantId == null || provider == null) {
            throw new IllegalArgumentException("tenantId and provider are required");
        }
        this.tenantId = tenantId;
        this.allowedScopes = Collections.unmodifiableSet(new LinkedHashSet<>(
                allowedScopes == null ? Collections.emptySet() : allowedScopes));
        this.provider = provider;
    }

    /**
     * @return 租户标识
     */
    public TenantId getTenantId() {
        return tenantId;
    }

    /**
     * @return 该提供者配置允许的 Scope 集合，用于授权决策
     */
    public Set<String> getAllowedScopes() {
        return allowedScopes;
    }

    /**
     * @return 密钥已解析、端点已构建的社交登录提供者
     */
    public SocialLoginProvider getProvider() {
        return provider;
    }
}
