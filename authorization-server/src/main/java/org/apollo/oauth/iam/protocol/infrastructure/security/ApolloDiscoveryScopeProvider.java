package org.apollo.oauth.iam.protocol.infrastructure.security;

import com.github.sparkzxl.iam.server.metadata.DiscoveryScopeProvider;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.platform.domain.repository.OauthScopeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo发现作用域提供者。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloDiscoveryScopeProvider implements DiscoveryScopeProvider {

    private final OauthScopeRepository oauthScopeRepository;

    /**
     * ApolloDiscoveryScopeProvider构造器。
     *
     * @param oauthScopeRepository OAuth作用域Repository参数
     */
    public ApolloDiscoveryScopeProvider(OauthScopeRepository oauthScopeRepository) {
        this.oauthScopeRepository = oauthScopeRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<String> discoveryScopes() {
        try {
            return oauthScopeRepository.listDiscoveryEnabledScopeCodes();
        } catch (RuntimeException ex) {
            log.warn("Failed to resolve discovery scopes; server will fall back to defaults", ex);
            return null;
        }
    }
}
