package org.apollo.oauth.iam.protocol.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.client.auth.ClientAuthenticationProvider;
import com.github.sparkzxl.iam.server.client.auth.ClientAuthenticationRequest;
import com.github.sparkzxl.iam.server.client.auth.ClientAuthenticationResult;
import java.util.Collections;
import org.apollo.oauth.administration.application.application.service.ClientAuthenticationSecurityGuard;
import org.apollo.oauth.administration.application.domain.repository.ApplicationSecurityPolicyRepository;
import org.apollo.oauth.administration.application.domain.repository.ClientAuthAttemptRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationSecurityPolicy;
import org.apollo.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 策略Enforcing客户端认证提供方测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class PolicyEnforcingClientAuthenticationProviderTest {

    @Mock
    private RegisteredClientRepository clientRepository;
    @Mock
    private ApplicationSecurityPolicyRepository policyRepository;
    @Mock
    private ClientAuthAttemptRepository attemptRepository;
    @Mock
    private RedisOps redisOps;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ClientAuthenticationProvider delegate;

    @Test
    void nullRequestReturnsInvalidClientWithoutFurtherAuthentication() {
        ClientAuthenticationResult result = provider().authenticate(null);

        assertTrue(result.isFailure());
        assertEquals("invalid_client", result.errorCode());
        assertEquals("Missing client_id", result.errorDescription());
        verify(clientRepository, never()).findByClientId(anyString());
        verify(delegate, never()).authenticate(org.mockito.ArgumentMatchers.any(ClientAuthenticationRequest.class));
    }

    @Test
    void lockPreventsCredentialVerification() {
        RegisteredClient client = RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("client_secret_post")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a"))
                .build();
        when(clientRepository.findByClientId("client-a")).thenReturn(client);
        when(policyRepository.findByTenantIdAndAppId("tenant-a", "client-a"))
                .thenReturn(new ApplicationSecurityPolicy().setTenantId("tenant-a").setAppId("client-a")
                        .setClientAuthMaxAttempts(5).setCredentialAuthMaxAttempts(5)
                        .setAttemptWindowSeconds(900).setLockDurationSeconds(900));
        when(redisOps.getStringRedisTemplate()).thenReturn(stringRedisTemplate);
        when(stringRedisTemplate.hasKey(anyString())).thenReturn(true);
        ClientAuthenticationResult result = provider().authenticate(
                new ClientAuthenticationRequest("client-a", "wrong", "client_secret_post"));

        assertTrue(result.isFailure());
        verify(delegate, never()).authenticate(org.mockito.ArgumentMatchers.any(ClientAuthenticationRequest.class));
    }

    @Test
    void guardInfrastructureFailurePropagatesAsAServerFailure() {
        RegisteredClient client = RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("client_secret_post")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a"))
                .build();
        when(clientRepository.findByClientId("client-a")).thenReturn(client);

        when(policyRepository.findByTenantIdAndAppId("tenant-a", "client-a"))
                .thenReturn(new ApplicationSecurityPolicy().setTenantId("tenant-a").setAppId("client-a")
                        .setClientAuthMaxAttempts(5).setCredentialAuthMaxAttempts(5)
                        .setAttemptWindowSeconds(900).setLockDurationSeconds(900));
        when(redisOps.getStringRedisTemplate()).thenReturn(stringRedisTemplate);
        IllegalStateException failure = new IllegalStateException("redis unavailable");
        when(stringRedisTemplate.hasKey(anyString())).thenThrow(failure);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> provider().authenticate(
                new ClientAuthenticationRequest("client-a", "secret", "client_secret_post")));

        assertSame(failure, thrown);
        verify(delegate, never()).authenticate(org.mockito.ArgumentMatchers.any(ClientAuthenticationRequest.class));
    }

    @Test
    void unknownClientReturnsInvalidClientWithoutCredentialVerification() {
        when(clientRepository.findByClientId("client-a")).thenThrow(
                new RegisteredClientNotFoundException());

        ClientAuthenticationResult result = provider().authenticate(
                new ClientAuthenticationRequest("client-a", "secret", "client_secret_post"));

        assertTrue(result.isFailure());
        assertEquals("invalid_client", result.errorCode());
        verify(delegate, never()).authenticate(org.mockito.ArgumentMatchers.any(ClientAuthenticationRequest.class));
    }

    @Test
    void malformedTenantAttributeReturnsInvalidClientWithoutCallingTheGuardOrDelegate() {
        RegisteredClient client = RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("client_secret_post")
                .attributes(Collections.singletonMap("tenant_id", Long.valueOf(42L)))
                .build();
        when(clientRepository.findByClientId("client-a")).thenReturn(client);

        ClientAuthenticationResult result = provider().authenticate(
                new ClientAuthenticationRequest("client-a", "secret", "client_secret_post"));

        assertTrue(result.isFailure());
        assertEquals("invalid_client", result.errorCode());
        assertEquals("Client authentication failed", result.errorDescription());
        verify(delegate, never()).authenticate(org.mockito.ArgumentMatchers.any(ClientAuthenticationRequest.class));
    }

    @AfterEach
    void clearBoundContext() {
        OauthContextHolder.clear();
    }

    @Test
    void boundContextTenantMatchingTheAuthenticatedClientIsAccepted() {
        bindContext(OauthContext.of("client-a", OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                .withAttribute(ApolloOauthContextBinder.TENANT_ID_KEY, "tenant-a")
                .withTenantId(TenantId.of("tenant-a")));
        ClientAuthenticationResult delegateResult = ClientAuthenticationResult.success(
                RegisteredClient.builder("client-a").build());
        when(delegate.authenticate(any(ClientAuthenticationRequest.class))).thenReturn(delegateResult);

        ClientAuthenticationResult result = providerAllowing("tenant-a").authenticate(
                new ClientAuthenticationRequest("client-a", "secret", "client_secret_post"));

        assertTrue(result.isSuccess());
        assertSame(delegateResult, result);
    }

    @Test
    void boundContextTenantDifferentFromTheAuthenticatedClientFailsClosedAsInvalidClient() {
        bindContext(OauthContext.of("client-a", OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                .withAttribute(ApolloOauthContextBinder.TENANT_ID_KEY, "tenant-b"));
        when(delegate.authenticate(any(ClientAuthenticationRequest.class))).thenReturn(
                ClientAuthenticationResult.success(RegisteredClient.builder("client-a").build()));

        ClientAuthenticationResult result = providerAllowing("tenant-a").authenticate(
                new ClientAuthenticationRequest("client-a", "secret", "client_secret_post"));

        assertTrue(result.isFailure());
        assertEquals("invalid_client", result.errorCode());
        assertEquals("Client authentication failed", result.errorDescription());
    }

    @Test
    void boundTypedTenantIdDifferentFromTheAuthenticatedClientFailsClosedAsInvalidClient() {
        OauthContextHolder.bindDirect(OauthContext.of("client-a", OauthContext.Source.OAUTH_INTERACTION)
                .withAttribute(ApolloOauthContextBinder.TENANT_ID_KEY, "tenant-b")
                .withTenantId(TenantId.of("tenant-b")));
        when(delegate.authenticate(any(ClientAuthenticationRequest.class))).thenReturn(
                ClientAuthenticationResult.success(RegisteredClient.builder("client-a").build()));

        ClientAuthenticationResult result = providerAllowing("tenant-a").authenticate(
                new ClientAuthenticationRequest("client-a", "secret", "client_secret_post"));

        assertTrue(result.isFailure());
        assertEquals("invalid_client", result.errorCode());
    }

    @Test
    void requestWithoutBoundContextFailsClosedAsInvalidClient() {
        when(delegate.authenticate(any(ClientAuthenticationRequest.class))).thenReturn(
                ClientAuthenticationResult.success(RegisteredClient.builder("client-a").build()));

        ClientAuthenticationResult result = providerAllowing("tenant-a").authenticate(
                new ClientAuthenticationRequest("client-a", "secret", "client_secret_post"));

        assertTrue(result.isFailure());
        assertEquals("invalid_client", result.errorCode());
        assertEquals("Client authentication failed", result.errorDescription());
    }

    private void bindContext(OauthContext context) {
        new ApolloOauthContextBinder().bind(context);
    }

    private PolicyEnforcingClientAuthenticationProvider providerAllowing(String tenantId) {
        RegisteredClient client = RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("client_secret_post")
                .attributes(Collections.singletonMap("tenant_id", tenantId))
                .build();
        when(clientRepository.findByClientId("client-a")).thenReturn(client);
        ClientAuthenticationSecurityGuard guard = mock(ClientAuthenticationSecurityGuard.class);
        when(guard.allows(anyString(), anyString(), any()))
                .thenReturn(ClientAuthenticationSecurityGuard.ClientAuthDecision.allowed(tenantId, "client-a", null));
        return new PolicyEnforcingClientAuthenticationProvider(clientRepository, delegate, guard);
    }

    private PolicyEnforcingClientAuthenticationProvider provider() {
        return new PolicyEnforcingClientAuthenticationProvider(clientRepository, delegate,
                new ClientAuthenticationSecurityGuard(policyRepository, redisOps, attemptRepository, new ObjectMapper()));
    }
}
