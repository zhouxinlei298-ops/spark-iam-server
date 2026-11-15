package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.server.metadata.DiscoveryScopeProvider;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicyQuery;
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

    private final ScopePolicyQuery scopePolicyQuery;

    /**
     * ApolloDiscoveryScopeProvider构造器。
     *
     * @param scopePolicyQuery OAuth 作用域快照查询
     */
    public ApolloDiscoveryScopeProvider(ScopePolicyQuery scopePolicyQuery) {
        this.scopePolicyQuery = scopePolicyQuery;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<String> discoveryScopes() {
        try {
            return scopePolicyQuery.listDiscoveryEnabledScopeCodes();
        } catch (RuntimeException ex) {
            log.warn("Failed to resolve discovery scopes; server will fall back to defaults", ex);
            return null;
        }
    }
}
