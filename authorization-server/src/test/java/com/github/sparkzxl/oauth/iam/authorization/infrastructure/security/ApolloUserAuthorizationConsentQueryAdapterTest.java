package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.consent.AuthorizationConsent;
import com.github.sparkzxl.iam.server.consent.AuthorizationConsentService;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.UserAuthorizationClientQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.UserAuthorizationClientSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.token.UserAuthorizationConsentSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Apollo用户授权同意查询适配器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
@ExtendWith(MockitoExtension.class)
class ApolloUserAuthorizationConsentQueryAdapterTest {

    private static final String TENANT_ID = "tenant-a";
    private static final String SUBJECT = "subject-1";
    private static final String PRINCIPAL_NAME = "admin";

    @Mock
    private AuthorizationConsentService consentService;

    @Mock
    private AuthorizationService authorizationService;

    @Mock
    private UserAuthorizationClientQuery userAuthorizationClientQuery;

    private ApolloUserAuthorizationConsentQueryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new ApolloUserAuthorizationConsentQueryAdapter(consentService, authorizationService,
                userAuthorizationClientQuery);
    }

    @Test
    void listReturnsOnlyActiveConsentForEnabledClientInCurrentTenant() {
        when(userAuthorizationClientQuery.listActiveByTenantId(TENANT_ID))
                .thenReturn(Collections.singletonList(client("app-a", "Application app-a", TENANT_ID)));
        when(consentService.find("app-a", PRINCIPAL_NAME))
                .thenReturn(Optional.of(consent("app-a")));

        List<UserAuthorizationConsentSnapshot> result =
                adapter.findByPrincipalAndTenant(SUBJECT, PRINCIPAL_NAME, TENANT_ID);

        assertEquals(1, result.size());
        assertEquals("app-a", result.get(0).getRegisteredClientId());
        assertEquals("Application app-a", result.get(0).getClientName());
        verify(consentService, never()).find("app-b", PRINCIPAL_NAME);
    }

    @Test
    void listExcludesMissingOrRevokedConsent() {
        when(userAuthorizationClientQuery.listActiveByTenantId(TENANT_ID))
                .thenReturn(Collections.singletonList(client("app-a", "Application app-a", TENANT_ID)));
        when(consentService.find("app-a", PRINCIPAL_NAME)).thenReturn(Optional.empty());
        when(consentService.find("app-a", SUBJECT)).thenReturn(Optional.empty());

        assertTrue(adapter.findByPrincipalAndTenant(SUBJECT, PRINCIPAL_NAME, TENANT_ID).isEmpty());
    }

    @Test
    void revokeValidatesTenantBeforeTouchingProtocolStores() {
        when(userAuthorizationClientQuery.findByRegisteredClientId("app-a"))
                .thenReturn(Optional.of(client("app-a", "Application app-a", "tenant-b")));

        assertFalse(adapter.revoke(SUBJECT, PRINCIPAL_NAME, TENANT_ID, "app-a"));

        verify(authorizationService, never()).findByRegisteredClientId(anyString());
        verify(consentService, never()).revoke(anyString(), anyString());
    }

    @Test
    void revokeRemovesOnlyAuthorizationsForCurrentSubjectAndTenantThenRevokesConsent() {
        when(userAuthorizationClientQuery.findByRegisteredClientId("app-a"))
                .thenReturn(Optional.of(client("app-a", "Application app-a", TENANT_ID)));
        Authorization own = authorization("auth-own", identity(SUBJECT, TENANT_ID));
        Authorization otherSubject = authorization("auth-subject", identity("subject-2", TENANT_ID));
        Authorization otherTenant = authorization("auth-tenant", identity(SUBJECT, "tenant-b"));
        when(authorizationService.findByRegisteredClientId("app-a"))
                .thenReturn(Arrays.asList(own, otherSubject, otherTenant));
        when(consentService.revoke("app-a", PRINCIPAL_NAME)).thenReturn(true);
        when(consentService.revoke("app-a", SUBJECT)).thenReturn(false);

        assertTrue(adapter.revoke(SUBJECT, PRINCIPAL_NAME, TENANT_ID, "app-a"));

        verify(authorizationService).remove("auth-own");
        verify(authorizationService, never()).remove("auth-subject");
        verify(authorizationService, never()).remove("auth-tenant");
        verify(consentService).revoke("app-a", PRINCIPAL_NAME);
        verify(consentService).revoke("app-a", SUBJECT);
    }

    @Test
    void revokeAllUsesCurrentConsentsAndCountsActualRevocationsOnly() {
        when(userAuthorizationClientQuery.listActiveByTenantId(TENANT_ID)).thenReturn(Arrays.asList(
                client("app-a", "Application app-a", TENANT_ID),
                client("app-b", "Application app-b", TENANT_ID),
                client("app-c", "Application app-c", TENANT_ID)));
        when(consentService.find("app-a", PRINCIPAL_NAME)).thenReturn(Optional.of(consent("app-a")));
        when(consentService.find("app-b", PRINCIPAL_NAME)).thenReturn(Optional.of(consent("app-b")));
        when(consentService.find("app-c", PRINCIPAL_NAME)).thenReturn(Optional.of(consent("app-c")));
        when(userAuthorizationClientQuery.findByRegisteredClientId("app-a"))
                .thenReturn(Optional.of(client("app-a", "Application app-a", TENANT_ID)));
        when(userAuthorizationClientQuery.findByRegisteredClientId("app-b"))
                .thenReturn(Optional.of(client("app-b", "Application app-b", TENANT_ID)));
        when(userAuthorizationClientQuery.findByRegisteredClientId("app-c"))
                .thenReturn(Optional.of(client("app-c", "Application app-c", TENANT_ID)));
        when(authorizationService.findByRegisteredClientId(anyString())).thenReturn(Collections.emptyList());
        when(consentService.revoke("app-a", PRINCIPAL_NAME)).thenReturn(true);
        when(consentService.revoke("app-b", PRINCIPAL_NAME)).thenReturn(false);
        when(consentService.revoke("app-c", PRINCIPAL_NAME)).thenReturn(true);
        when(consentService.revoke("app-a", SUBJECT)).thenReturn(false);
        when(consentService.revoke("app-b", SUBJECT)).thenReturn(false);
        when(consentService.revoke("app-c", SUBJECT)).thenReturn(false);

        int revokedCount = adapter.revokeAll(SUBJECT, PRINCIPAL_NAME, TENANT_ID);

        assertEquals(2, revokedCount);
        verify(userAuthorizationClientQuery).listActiveByTenantId(TENANT_ID);
        verify(userAuthorizationClientQuery).findByRegisteredClientId("app-a");
        verify(userAuthorizationClientQuery).findByRegisteredClientId("app-b");
        verify(userAuthorizationClientQuery).findByRegisteredClientId("app-c");
        verify(consentService).revoke("app-a", PRINCIPAL_NAME);
        verify(consentService).revoke("app-b", PRINCIPAL_NAME);
        verify(consentService).revoke("app-c", PRINCIPAL_NAME);
        verify(consentService).revoke("app-a", SUBJECT);
        verify(consentService).revoke("app-b", SUBJECT);
        verify(consentService).revoke("app-c", SUBJECT);
    }

    private static UserAuthorizationClientSnapshot client(String appId, String appName, String tenantId) {
        return new UserAuthorizationClientSnapshot(appId, appName, tenantId);
    }

    private static AuthorizationConsent consent(String appId) {
        Instant now = Instant.now();
        return new AuthorizationConsent(appId, PRINCIPAL_NAME,
                new LinkedHashSet<>(Arrays.asList("openid", "profile")), Collections.emptySet(),
                now.minusSeconds(60), now, null);
    }

    private static Authorization authorization(String id, AuthenticatedIdentity identity) {
        return new Authorization(id, "family-" + id, "app-a", identity.principal().username(),
                identity, OAuth2Grant.AUTHORIZATION_CODE, Collections.singleton("openid"), null, null,
                Instant.now(), Collections.emptyMap(), null, 0L, null, null);
    }

    private static AuthenticatedIdentity identity(String subject, String tenantId) {
        return new AuthenticatedIdentity(
                new IdentityPrincipal(subject, "user-" + subject, subject, subject + "@example.com",
                        tenantId, Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }
}
