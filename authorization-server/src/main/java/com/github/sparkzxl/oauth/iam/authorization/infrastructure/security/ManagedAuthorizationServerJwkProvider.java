package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.oidc.client.jwks.JwkSet;

/**
 * Managed授权ServerJWK提供者。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface ManagedAuthorizationServerJwkProvider {

    /**
     * 加载JWKSet。
     *
     * @return 处理结果
     */
    JwkSet loadJwkSet();
}
