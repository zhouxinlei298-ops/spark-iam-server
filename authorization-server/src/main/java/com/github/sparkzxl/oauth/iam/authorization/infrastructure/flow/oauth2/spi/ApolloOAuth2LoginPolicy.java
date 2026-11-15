package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.oauth2.spi;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.oauth2.client.flow.policy.OAuth2LoginPolicy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * ApolloO认证2登录策略。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloOAuth2LoginPolicy implements OAuth2LoginPolicy {

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean allow(String registrationId, AuthenticatedIdentity identity) {
        return identity != null && identity.principal() != null;
    }
}
