package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.oidc.client.jwks.Jwk;
import com.github.sparkzxl.iam.oidc.client.jwks.JwkSet;
import com.github.sparkzxl.iam.server.jwk.AuthorizationServerJwkSource;

/**
 * Managed授权ServerJWK来源。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class ManagedAuthorizationServerJwkSource implements AuthorizationServerJwkSource {

    private final ManagedAuthorizationServerJwkProvider provider;

    /**
     * ManagedAuthorizationServerJwkSource构造器。
     *
     * @param provider 提供方参数
     */
    public ManagedAuthorizationServerJwkSource(ManagedAuthorizationServerJwkProvider provider) {
        if (provider == null) {
            throw new IllegalArgumentException("provider must not be null");
        }
        this.provider = provider;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public JwkSet jwkSet() {
        JwkSet jwkSet = provider.loadJwkSet();
        if (jwkSet == null || jwkSet.keys() == null || jwkSet.keys().isEmpty()) {
            throw new IllegalStateException("Managed signing-key provider returned no JWKs");
        }
        Jwk activeKey = jwkSet.keys().get(0);
        if (activeKey == null || isBlank(activeKey.keyId()) || isBlank(activeKey.privateKeyParameter("d"))) {
            throw new IllegalStateException(
                    "Managed signing-key provider must return an active private signing JWK first");
        }
        return jwkSet;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
