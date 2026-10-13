package org.apollo.oauth.iam.protocol.infrastructure.security;

import com.github.sparkzxl.iam.server.client.RegisteredClient;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientScopeRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientScope;
import org.apollo.oauth.administration.platform.domain.repository.OauthScopeRepository;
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
    private ApplicationClientScopeRepository clientScopeRepository;
    @Mock
    private OauthScopeRepository oauthScopeRepository;

    private ApolloScopeConsentPolicy policy;
    private RegisteredClient client;

    @BeforeEach
    void setUp() {
        policy = new ApolloScopeConsentPolicy(clientScopeRepository, oauthScopeRepository);
        client = RegisteredClient.builder("app-1").build();
        lenient().when(oauthScopeRepository.listConsentRequiredScopeCodes())
                .thenReturn(new LinkedHashSet<>(Collections.singletonList("consent_scope")));
    }

    @Test
    void autoApprovedScopeIsReturnedWhenFlagged() {
        when(clientScopeRepository.listByAppIdForProtocol("app-1")).thenReturn(Arrays.asList(
                new ApplicationClientScope().setScopeCode("profile").setAutoApprove(Boolean.TRUE),
                new ApplicationClientScope().setScopeCode("email").setAutoApprove(Boolean.FALSE)));

        Set<String> result = policy.autoApprovedScopes(client, setOf("profile", "email"));

        assertTrue(result.contains("profile"));
        assertFalse(result.contains("email"));
    }

    @Test
    void displayOnConsentHiddenScopeIsAutoApprovedEvenWithoutAssociation() {
        // openid 为 display_on_consent=0（隐藏）——无需客户端关联即可静默自动批准
        when(clientScopeRepository.listByAppIdForProtocol("app-1")).thenReturn(Collections.emptyList());
        lenient().when(oauthScopeRepository.listHiddenFromConsentScopeCodes())
                .thenReturn(new LinkedHashSet<>(Collections.singletonList("openid")));

        Set<String> result = policy.autoApprovedScopes(client, setOf("openid", "profile"));

        assertTrue(result.contains("openid"));
        assertFalse(result.contains("profile"));
    }

    @Test
    void consentRequiredScopeIsNeverAutoApprovedEvenIfFlagged() {
        when(clientScopeRepository.listByAppIdForProtocol("app-1")).thenReturn(
                Collections.singletonList(new ApplicationClientScope().setScopeCode("consent_scope").setAutoApprove(Boolean.TRUE)));

        Set<String> result = policy.autoApprovedScopes(client, setOf("consent_scope"));

        assertFalse(result.contains("consent_scope"));
    }

    @Test
    void offlineAccessIsNeverAutoApprovedEvenIfFlagged() {
        when(clientScopeRepository.listByAppIdForProtocol("app-1")).thenReturn(
                Collections.singletonList(new ApplicationClientScope().setScopeCode("offline_access").setAutoApprove(Boolean.TRUE)));

        Set<String> result = policy.autoApprovedScopes(client, setOf("offline_access"));

        assertFalse(result.contains("offline_access"));
    }

    @Test
    void scopeNotAssociatedIsNotAutoApproved() {
        when(clientScopeRepository.listByAppIdForProtocol("app-1")).thenReturn(Collections.emptyList());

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
        when(clientScopeRepository.listByAppIdForProtocol("app-1")).thenThrow(failure);

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> policy.autoApprovedScopes(client, setOf("profile")));

        assertSame(failure, thrown);
    }

    @Test
    void dbFailureOnConsentRequiredPropagatesRatherThanAutoApproving() {
        RuntimeException failure = new RuntimeException("db down");
        when(clientScopeRepository.listByAppIdForProtocol("app-1")).thenReturn(
                Collections.singletonList(new ApplicationClientScope().setScopeCode("profile").setAutoApprove(Boolean.TRUE)));
        when(oauthScopeRepository.listConsentRequiredScopeCodes()).thenThrow(failure);

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> policy.autoApprovedScopes(client, setOf("profile", "offline_access")));

        assertSame(failure, thrown);
    }

    private Set<String> setOf(String... values) {
        return new LinkedHashSet<>(Arrays.asList(values));
    }
}
