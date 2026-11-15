package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.oauth2.OidcScopes;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.consent.ScopeConsentPolicy;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClientScopePolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClientScopePolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicyQuery;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo作用域同意策略。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloScopeConsentPolicy implements ScopeConsentPolicy {

    private final ClientScopePolicyQuery clientScopePolicyQuery;
    private final ScopePolicyQuery scopePolicyQuery;

    /**
     * ApolloScopeConsentPolicy构造器。
     *
     * @param clientScopePolicyQuery 客户端作用域策略查询
     * @param scopePolicyQuery  OAuth 作用域快照查询
     */
    public ApolloScopeConsentPolicy(ClientScopePolicyQuery clientScopePolicyQuery,
                                    ScopePolicyQuery scopePolicyQuery) {
        this.clientScopePolicyQuery = clientScopePolicyQuery;
        this.scopePolicyQuery = scopePolicyQuery;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<String> autoApprovedScopes(RegisteredClient client, Set<String> requestedScopes) {
        if (requestedScopes == null || requestedScopes.isEmpty()) {
            return Collections.emptySet();
        }
        String appId = client == null ? null : client.clientId();
        Set<String> autoApprovedByClient = resolveAutoApprovedScopes(appId);
        autoApprovedByClient.addAll(resolveHiddenScopes());
        Set<String> alwaysConsent = resolveScopesAlwaysRequiringConsent();

        Set<String> result = new LinkedHashSet<>(requestedScopes);
        result.retainAll(autoApprovedByClient);
        result.removeAll(alwaysConsent);
        result.remove(OidcScopes.OFFLINE_ACCESS);
        return result;
    }

    /**
     * 解析AutoApproved作用域。
     *
     * @param appId 应用ID
     * @return 结果列表，无匹配记录时为空
     */
    private Set<String> resolveAutoApprovedScopes(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return Collections.emptySet();
        }
        List<ClientScopePolicySnapshot> associations = clientScopePolicyQuery.listByAppIdForProtocol(appId);
        Set<String> codes = new LinkedHashSet<>();
        for (ClientScopePolicySnapshot association : associations) {
            if (Boolean.TRUE.equals(association.getAutoApprove()) && association.getScopeCode() != null) {
                codes.add(association.getScopeCode().trim());
            }
        }
        return codes;
    }

    /**
     * 解析作用域AlwaysRequiring同意。
     *
     * @return 结果列表，无匹配记录时为空
     */
    private Set<String> resolveScopesAlwaysRequiringConsent() {
        Set<String> codes = new LinkedHashSet<>(scopePolicyQuery.listConsentRequiredScopeCodes());
        codes.add(OidcScopes.OFFLINE_ACCESS);
        return codes;
    }

    /**
     * 解析Hidden作用域。
     *
     * @return 结果列表，无匹配记录时为空
     */
    private Set<String> resolveHiddenScopes() {
        return scopePolicyQuery.listHiddenFromConsentScopeCodes();
    }
}
