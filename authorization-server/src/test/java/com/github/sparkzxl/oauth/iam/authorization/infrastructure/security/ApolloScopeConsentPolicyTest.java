package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.server.client.RegisteredClient;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClientScopePolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClientScopePolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicyQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Apollo作用域同意策略测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class ApolloScopeConsentPolicyTest {

    @Mock
    private ClientScopePolicyQuery clientScopePolicyQuery;
    @Mock
    private ScopePolicyQuery scopePolicyQuery;

    private ApolloScopeConsentPolicy policy;
    private RegisteredClient client;

    @BeforeEach
    void setUp() {
        policy = new ApolloScopeConsentPolicy(clientScopePolicyQuery, scopePolicyQuery);
        client = RegisteredClient.builder("app-1").build();
        lenient().when(scopePolicyQuery.listConsentRequiredScopeCodes())
                .thenReturn(new LinkedHashSet<>(Collections.singletonList("consent_scope")));
    }

    @Test
    void autoApprovedScopeIsReturnedWhenFlagged() {
        when(clientScopePolicyQuery.listByAppIdForProtocol("app-1")).thenReturn(Arrays.asList(
                ClientScopePolicySnapshot.builder().scopeCode("profile").autoApprove(Boolean.TRUE).build(),
                ClientScopePolicySnapshot.builder().scopeCode("email").autoApprove(Boolean.FALSE).build()));

        Set<String> result = policy.autoApprovedScopes(client, setOf("profile", "email"));

        assertTrue(result.contains("profile"));
        assertFalse(result.contains("email"));
    }

    @Test
    void displayOnConsentHiddenScopeIsAutoApprovedEvenWithoutAssociation() {
        // openid 为 display_on_consent=0（隐藏）——无需客户端关联即可静默自动批准
        when(clientScopePolicyQuery.listByAppIdForProtocol("app-1")).thenReturn(Collections.emptyList());
        lenient().when(scopePolicyQuery.listHiddenFromConsentScopeCodes())
                .thenReturn(new LinkedHashSet<>(Collections.singletonList("openid")));

        Set<String> result = policy.autoApprovedScopes(client, setOf("openid", "profile"));

        assertTrue(result.contains("openid"));
        assertFalse(result.contains("profile"));
    }

    @Test
    void consentRequiredScopeIsNeverAutoApprovedEvenIfFlagged() {
        when(clientScopePolicyQuery.listByAppIdForProtocol("app-1")).thenReturn(
                Collections.singletonList(ClientScopePolicySnapshot.builder().scopeCode("consent_scope").autoApprove(Boolean.TRUE).build()));

        Set<String> result = policy.autoApprovedScopes(client, setOf("consent_scope"));

        assertFalse(result.contains("consent_scope"));
    }

    @Test
    void offlineAccessIsNeverAutoApprovedEvenIfFlagged() {
        when(clientScopePolicyQuery.listByAppIdForProtocol("app-1")).thenReturn(
                Collections.singletonList(ClientScopePolicySnapshot.builder().scopeCode("offline_access").autoApprove(Boolean.TRUE).build()));

        Set<String> result = policy.autoApprovedScopes(client, setOf("offline_access"));

        assertFalse(result.contains("offline_access"));
    }

    @Test
    void scopeNotAssociatedIsNotAutoApproved() {
        when(clientScopePolicyQuery.listByAppIdForProtocol("app-1")).thenReturn(Collections.emptyList());

        Set<String> result = policy.autoApprovedScopes(client, setOf("profile"));

        assertTrue(result.isEmpty());
    }

    @Test
    void emptyRequestedScopesReturnsEmpty() {
        Set<String> result = policy.autoApprovedScopes(client, Collections.emptySet());

        assertTrue(result.isEmpty());
    }

    @Test
    void dbFailureOnAutoApproveResolutionPropagates() {
        RuntimeException failure = new RuntimeException("db down");
        when(clientScopePolicyQuery.listByAppIdForProtocol("app-1")).thenThrow(failure);

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> policy.autoApprovedScopes(client, setOf("profile")));

        assertSame(failure, thrown);
    }

    @Test
    void dbFailureOnConsentRequiredPropagatesRatherThanAutoApproving() {
        RuntimeException failure = new RuntimeException("db down");
        when(clientScopePolicyQuery.listByAppIdForProtocol("app-1")).thenReturn(
                Collections.singletonList(ClientScopePolicySnapshot.builder().scopeCode("profile").autoApprove(Boolean.TRUE).build()));
        when(scopePolicyQuery.listConsentRequiredScopeCodes()).thenThrow(failure);

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> policy.autoApprovedScopes(client, setOf("profile", "offline_access")));

        assertSame(failure, thrown);
    }

    @Test
    void hiddenScopeReadFailureCannotAutoApproveAnything() {
        RuntimeException failure = new RuntimeException("source unavailable");
        when(clientScopePolicyQuery.listByAppIdForProtocol("app-1")).thenReturn(Collections.emptyList());
        when(scopePolicyQuery.listHiddenFromConsentScopeCodes()).thenThrow(failure);
        assertSame(failure, assertThrows(RuntimeException.class,
                () -> policy.autoApprovedScopes(client, setOf("profile"))));
    }

    private Set<String> setOf(String... values) {
        return new LinkedHashSet<>(Arrays.asList(values));
    }
}
