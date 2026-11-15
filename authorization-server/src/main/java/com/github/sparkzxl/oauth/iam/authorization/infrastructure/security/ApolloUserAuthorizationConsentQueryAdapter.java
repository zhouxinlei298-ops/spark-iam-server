package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.consent.AuthorizationConsent;
import com.github.sparkzxl.iam.server.consent.AuthorizationConsentService;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.application.UserAuthorizationClientQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.UserAuthorizationClientSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.token.UserAuthorizationConsentQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.token.UserAuthorizationConsentSnapshot;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 将 SparkIAM 授权同意存储适配为个人设置管理契约。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-21 21:30:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloUserAuthorizationConsentQueryAdapter implements UserAuthorizationConsentQuery {

    private final AuthorizationConsentService consentService;
    private final AuthorizationService authorizationService;
    private final UserAuthorizationClientQuery userAuthorizationClientQuery;

    /**
     * ApolloUserAuthorizationConsentQueryAdapter构造器。
     *
     * @param consentService               同意服务参数
     * @param authorizationService         授权服务参数
     * @param userAuthorizationClientQuery 用户授权客户端查询条件
     */
    public ApolloUserAuthorizationConsentQueryAdapter(AuthorizationConsentService consentService,
                                                      AuthorizationService authorizationService,
                                                      UserAuthorizationClientQuery userAuthorizationClientQuery) {
        this.consentService = consentService;
        this.authorizationService = authorizationService;
        this.userAuthorizationClientQuery = userAuthorizationClientQuery;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserAuthorizationConsentSnapshot> findByPrincipalAndTenant(String subjectId,
                                                                           String principalName,
                                                                           String tenantId) {
        if (StringUtils.isBlank(subjectId) || StringUtils.isBlank(principalName)
                || StringUtils.isBlank(tenantId)) {
            return Collections.emptyList();
        }
        List<UserAuthorizationClientSnapshot> clients =
                userAuthorizationClientQuery.listActiveByTenantId(tenantId);
        if (clients.isEmpty()) {
            return Collections.emptyList();
        }

        List<UserAuthorizationConsentSnapshot> result = new ArrayList<>(clients.size());
        for (UserAuthorizationClientSnapshot client : clients) {
            if (client == null || !StringUtils.equals(tenantId, client.getTenantId())) {
                continue;
            }
            Optional<AuthorizationConsent> consent = findConsent(client.getRegisteredClientId(),
                    subjectId, principalName);
            if (consent.isPresent()) {
                result.add(snapshot(client, consent.get()));
            }
        }
        result.sort(Comparator.comparing(UserAuthorizationConsentSnapshot::getUpdatedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean revoke(String subjectId, String principalName, String tenantId, String registeredClientId) {
        if (StringUtils.isBlank(subjectId) || StringUtils.isBlank(principalName) || StringUtils.isBlank(tenantId)
                || StringUtils.isBlank(registeredClientId)) {
            return false;
        }
        Optional<UserAuthorizationClientSnapshot> client =
                userAuthorizationClientQuery.findByRegisteredClientId(registeredClientId);
        if (!client.isPresent() || !StringUtils.equals(tenantId, client.get().getTenantId())) {
            return false;
        }
        revokeAuthorizationRecords(registeredClientId, subjectId, tenantId);
        return revokeConsents(registeredClientId, subjectId, principalName);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int revokeAll(String subjectId, String principalName, String tenantId) {
        List<UserAuthorizationConsentSnapshot> currentConsents =
                findByPrincipalAndTenant(subjectId, principalName, tenantId);
        int revokedCount = 0;
        for (UserAuthorizationConsentSnapshot currentConsent : currentConsents) {
            if (currentConsent != null && revoke(subjectId, principalName, tenantId,
                    currentConsent.getRegisteredClientId())) {
                revokedCount++;
            }
        }
        return revokedCount;
    }

    private void revokeAuthorizationRecords(String registeredClientId, String subjectId, String tenantId) {
        List<Authorization> authorizations = authorizationService.findByRegisteredClientId(registeredClientId);
        for (Authorization authorization : authorizations) {
            if (authorization != null && belongsToPrincipal(authorization, subjectId, tenantId)) {
                authorizationService.remove(authorization.id());
            }
        }
    }

    private boolean belongsToPrincipal(Authorization authorization, String subjectId, String tenantId) {
        AuthenticatedIdentity identity = authorization.identity();
        return identity != null
                && identity.principal() != null
                && StringUtils.equals(subjectId, identity.principal().subject())
                && StringUtils.equals(tenantId, identity.principal().tenantId());
    }

    private Optional<AuthorizationConsent> findConsent(String appId, String subjectId, String principalName) {
        Optional<AuthorizationConsent> consent = consentService.find(appId, principalName);
        if (consent.isPresent() || StringUtils.equals(subjectId, principalName)) {
            return consent;
        }
        return consentService.find(appId, subjectId);
    }

    private boolean revokeConsents(String appId, String subjectId, String principalName) {
        boolean revoked = consentService.revoke(appId, principalName);
        if (!StringUtils.equals(subjectId, principalName)) {
            revoked = consentService.revoke(appId, subjectId) || revoked;
        }
        return revoked;
    }

    private UserAuthorizationConsentSnapshot snapshot(UserAuthorizationClientSnapshot client,
                                                      AuthorizationConsent consent) {
        return new UserAuthorizationConsentSnapshot(consent.registeredClientId(), client.getClientName(),
                client.getTenantId(), consent.authorizedScopes(), consent.createdAt(), consent.updatedAt());
    }
}
