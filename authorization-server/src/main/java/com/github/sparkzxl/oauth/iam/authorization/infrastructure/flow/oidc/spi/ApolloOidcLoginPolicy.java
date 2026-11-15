package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.oidc.spi;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.oidc.client.flow.policy.OidcLoginPolicy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * ApolloOIDC登录策略。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloOidcLoginPolicy implements OidcLoginPolicy {

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean allow(String registrationId, AuthenticatedIdentity identity) {
        return identity != null && identity.principal() != null;
    }
}
