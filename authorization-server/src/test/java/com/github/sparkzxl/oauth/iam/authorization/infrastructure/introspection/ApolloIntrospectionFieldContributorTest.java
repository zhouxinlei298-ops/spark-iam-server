package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.token.AccessToken;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.storage.AuthorizationStorageProjection;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 内省扩展字段贡献测试：只对受信调用方输出登记过的租户与受众事实，缺事实时省略而不是猜测。
 */
class ApolloIntrospectionFieldContributorTest {

    private static final String CALLER = "apollo-iam-server-introspect";
    private static final String THIRD_PARTY = "AP20261014103";
    private static final String RESOURCE = "https://api.example.test";

    private final Map<String, RegisteredClient> clients = new HashMap<>();
    private ApolloIntrospectionScopeProperties properties;
    private final Map<String, ApplicationProtocolProfileSnapshot> profiles = new HashMap<>();

    @BeforeEach
    void setUp() {
        registerClient("third-party-client", "zj-platform");
        properties = new ApolloIntrospectionScopeProperties();
        properties.setEnabled(true);
        profiles.put(CALLER, new ApplicationProtocolProfileSnapshot(CALLER,"t1",ApplicationProtocolProfileType.APOLLO_PROJECTED,1L,Collections.emptyList(),true,false));
    }

    @Test
    void contributesTenantAndAudienceForTrustedCaller() {
        Map<String, Object> fields = contributor().contribute(CALLER, authorization("third-party-client", RESOURCE));

        assertEquals("zj-platform", fields.get(ApolloIntrospectionFieldContributor.TENANT_ID_FIELD));
        assertEquals(RESOURCE, fields.get(ApolloIntrospectionFieldContributor.AUDIENCE_FIELD));
    }

    @Test
    void contributesNothingForCallerOutsideTrustedList() {
        Map<String, Object> fields = contributor().contribute(THIRD_PARTY, authorization("third-party-client", RESOURCE));

        assertTrue(fields.isEmpty());
    }

    @Test
    void omitsAudienceWhenTokenHasNoAuthorizedResource() {
        Map<String, Object> fields = contributor().contribute(CALLER, authorization("third-party-client", null));

        assertEquals("zj-platform", fields.get(ApolloIntrospectionFieldContributor.TENANT_ID_FIELD));
        assertFalse(fields.containsKey(ApolloIntrospectionFieldContributor.AUDIENCE_FIELD));
    }

    @Test
    void omitsTenantWhenClientRegistrationHasNoTenantAttribute() {
        registerClientWithoutTenant("tenant-less-client");

        Map<String, Object> fields = contributor().contribute(CALLER, authorization("tenant-less-client", RESOURCE));

        assertFalse(fields.containsKey(ApolloIntrospectionFieldContributor.TENANT_ID_FIELD));
        assertEquals(RESOURCE, fields.get(ApolloIntrospectionFieldContributor.AUDIENCE_FIELD));
    }

    @Test
    void omitsTenantWhenClientIsNoLongerRegistered() {
        Map<String, Object> fields = contributor().contribute(CALLER, authorization("removed-client", RESOURCE));

        assertFalse(fields.containsKey(ApolloIntrospectionFieldContributor.TENANT_ID_FIELD));
        assertEquals(RESOURCE, fields.get(ApolloIntrospectionFieldContributor.AUDIENCE_FIELD));
    }

    @Test
    void doesNotCarryTokenValueIntoContributedFields() {
        Map<String, Object> fields = contributor().contribute(CALLER, authorization("third-party-client", RESOURCE));

        assertFalse(fields.containsValue("at-token-value"));
    }

    private ApolloIntrospectionFieldContributor contributor() {
        return new ApolloIntrospectionFieldContributor(clientRepository(), properties, id -> Optional.ofNullable(profiles.get(id)));
    }

    private RegisteredClientRepository clientRepository() {
        return clientId -> {
            RegisteredClient client = clients.get(clientId);
            if (client == null) {
                throw new RegisteredClientNotFoundException();
            }
            return client;
        };
    }

    private void registerClient(String clientId, String tenantId) {
        clients.put(clientId, RegisteredClient.builder(clientId)
                .attributes(Collections.singletonMap("tenant_id", tenantId)).build());
    }

    private void registerClientWithoutTenant(String clientId) {
        clients.put(clientId, RegisteredClient.builder(clientId).attributes(Collections.emptyMap()).build());
    }

    private Authorization authorization(String clientId, String authorizedResource) {
        Instant now = Instant.now();
        IdentityPrincipal principal = new IdentityPrincipal(
                "user-1", "user-1", "user-1", null, null, Collections.emptyMap());
        AuthenticatedIdentity identity = new AuthenticatedIdentity(principal, Collections.emptySet(),
                now, Collections.emptyMap());
        Map<String, Object> attributes = new java.util.LinkedHashMap<>();
        if (authorizedResource != null) {
            attributes.put(AuthorizationStorageProjection.AUTHORIZED_RESOURCE, authorizedResource);
        }
        return new Authorization("auth-1", "family-1", clientId, "user-1", identity,
                OAuth2Grant.of("urn:example:authorization_code", "Authorization code grant"),
                Collections.emptySet(),
                new AccessToken("at-token-value", now, now.plusSeconds(3600), false), null, now,
                attributes);
    }
}
