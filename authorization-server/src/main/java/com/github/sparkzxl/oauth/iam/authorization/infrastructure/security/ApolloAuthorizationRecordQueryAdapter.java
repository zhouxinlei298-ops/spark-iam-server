package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import java.util.ArrayList;
import java.util.List;
import com.github.sparkzxl.oauth.administration.shared.contract.token.AuthorizationRecordQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.token.AuthorizationRecordSnapshot;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo授权记录查询适配器。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloAuthorizationRecordQueryAdapter implements AuthorizationRecordQuery {

    private final AuthorizationService authorizationService;

    /**
     * ApolloAuthorizationRecordQueryAdapter构造器。
     *
     * @param authorizationService 授权服务参数
     */
    public ApolloAuthorizationRecordQueryAdapter(AuthorizationService authorizationService) {
        this.authorizationService = authorizationService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<AuthorizationRecordSnapshot> findByAppId(String appId) {
        List<Authorization> authorizations = authorizationService.findByRegisteredClientId(appId);
        List<AuthorizationRecordSnapshot> snapshots = new ArrayList<>(authorizations.size());
        for (Authorization auth : authorizations) {
            snapshots.add(toSnapshot(auth));
        }
        return snapshots;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int revokeByAppId(String appId) {
        return authorizationService.revokeByRegisteredClientId(appId);
    }

    private AuthorizationRecordSnapshot toSnapshot(Authorization auth) {
        return new AuthorizationRecordSnapshot(
                auth.id(),
                auth.registeredClientId(),
                auth.principalName(),
                auth.grantType() != null ? auth.grantType().value() : null,
                auth.authorizedScopes(),
                auth.issuedAt(),
                auth.accessToken() != null ? auth.accessToken().expiresAt() : null,
                auth.accessToken() != null && auth.accessToken().invalidated(),
                auth.refreshToken() != null,
                auth.tokenFamilyId());
    }
}
