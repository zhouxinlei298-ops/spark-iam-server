package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.oidc.spi;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.oidc.client.flow.session.OidcSessionIssuer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * ApolloOIDC会话Issuer。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloOidcSessionIssuer implements OidcSessionIssuer {

    private static final Logger log = LoggerFactory.getLogger(ApolloOidcSessionIssuer.class);

    /**
     * {@inheritDoc}
     */
    @Override
    public void issue(String registrationId, AuthenticatedIdentity identity) {
        log.debug("OIDC login completed for registration [{}], subject [{}]",
                registrationId, identity != null ? identity.principal().subject() : "null");
    }
}
