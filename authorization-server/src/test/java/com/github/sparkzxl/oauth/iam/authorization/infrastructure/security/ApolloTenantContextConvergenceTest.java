package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.server.authorization.AuthorizationEndpointRequest;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStep;
import java.lang.reflect.Constructor;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextSnapshotQuery;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import com.github.sparkzxl.oauth.iam.shared.context.InteractionOauthContextResolver;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 租户上下文收敛测试：协议边界与交互边界使用同一套 tenantId 语义。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloTenantContextConvergenceTest {

    @Test
    void protocolBoundaryResolverOnlyDependsOnTheTrustedSnapshotQuery() {
        Constructor<?>[] constructors = ApolloClientContextSource.class.getConstructors();

        assertTrue(constructors.length >= 1);
        for (Constructor<?> constructor : constructors) {
            assertEquals(1, constructor.getParameterCount(),
                    "client context source must depend only on the trusted snapshot query: " + constructor);
            assertEquals(OAuthClientContextSnapshotQuery.class, constructor.getParameterTypes()[0],
                    "client context source must read only the trusted snapshot query: " + constructor);
        }
    }

    @Test
    void bothContextResolversWriteTheSameTypedTenantId() {
        OAuthClientContextSnapshotQuery snapshotQuery = mock(OAuthClientContextSnapshotQuery.class);
        when(snapshotQuery.findByClientId(ApplicationId.of("client-a")))
                .thenReturn(new OAuthClientContextSnapshot(ApplicationId.of("client-a"), TenantId.of("tenant-a")));
        ApolloClientContextSource protocolResolver = new ApolloClientContextSource(snapshotQuery);
        InteractionOauthContextResolver interactionResolver = new InteractionOauthContextResolver();

        assertEquals(tenantOf(protocolResolver.resolveByClientId("client-a")),
                tenantOf(interactionResolver.resolve(interaction("client-a", "tenant-a"))));
        assertEquals("tenant-a", tenantOf(protocolResolver.resolveByClientId("client-a")).orElseThrow(AssertionError::new));
        assertEquals("tenant-a", tenantOf(interactionResolver.resolve(
                interaction("client-a", "tenant-a"))).orElseThrow(AssertionError::new));
    }

    @Test
    void clientContextAlwaysPairsTheTypedTenantIdWithTheReservedAttribute() {
        OAuthClientContextSnapshotQuery snapshotQuery = mock(OAuthClientContextSnapshotQuery.class);
        when(snapshotQuery.findByClientId(ApplicationId.of("client-b")))
                .thenReturn(new OAuthClientContextSnapshot(ApplicationId.of("client-b"), TenantId.of("tenant-b")));

        OauthContext context = new ApolloClientContextSource(snapshotQuery)
                .resolveByClientId("client-b").orElseThrow(AssertionError::new);

        assertEquals("tenant-b", context.attribute(ApolloOauthContextBinder.TENANT_ID_KEY));
        assertEquals("tenant-b", context.tenantId().value());
    }

    private Optional<String> tenantOf(Optional<OauthContext> context) {
        return context.map(OauthContext::tenantId).map(com.github.sparkzxl.iam.core.context.TenantId::value);
    }

    private AuthorizationInteractionContext interaction(String clientId, String tenantId) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(ApolloOauthContextBinder.TENANT_ID_KEY, tenantId);
        return new AuthorizationInteractionContext("interaction-1",
                new AuthorizationEndpointRequest(clientId, "code", "https://client.example.com/callback",
                        Collections.singleton("openid"), "state", "challenge", "S256"),
                null, Instant.now(), Instant.now().plusSeconds(300), false,
                AuthorizationInteractionStep.LOGIN, null, null, attributes);
    }
}
