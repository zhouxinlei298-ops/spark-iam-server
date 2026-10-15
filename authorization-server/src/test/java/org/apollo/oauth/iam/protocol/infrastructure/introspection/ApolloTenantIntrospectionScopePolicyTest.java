package org.apollo.oauth.iam.protocol.infrastructure.introspection;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 宿主范围化内省策略测试：默认最严、白名单逐点放开、范围外一律拒绝并留审计。
 */
class ApolloTenantIntrospectionScopePolicyTest {

    private static final String CALLER = "apollo-iam-server-introspect";
    private static final String THIRD_PARTY = "AP20261014103";
    private static final String SAME_TENANT_CLIENT = "same-tenant-client";
    private static final String OTHER_TENANT_CLIENT = "other-tenant-client";

    private final Map<String, RegisteredClient> clients = new HashMap<>();
    private final List<IamAuditEvent> auditEvents = new ArrayList<>();
    private final AtomicInteger rateLimitChecks = new AtomicInteger();

    private ApolloIntrospectionScopeProperties properties;
    private boolean rateLimitAllows = true;

    @BeforeEach
    void setUp() {
        registerClient(CALLER, "zj-platform");
        registerClient(SAME_TENANT_CLIENT, "zj-platform");
        registerClient(OTHER_TENANT_CLIENT, "other-platform");
        registerClient(THIRD_PARTY, null);

        properties = new ApolloIntrospectionScopeProperties();
        properties.setEnabled(true);
        properties.setTrustedCallers(Collections.singletonList(CALLER));
    }

    @Test
    void allowsTrustedCallerIntrospectingSameTenantClient() {
        boolean allowed = policy().allows(CALLER, SAME_TENANT_CLIENT);

        assertTrue(allowed);
        assertEquals(1, auditEvents.size());
        assertEquals(ApolloIntrospectionScopeOutcome.SAME_TENANT.name(),
                auditEvents.get(0).attributes().get(IamAuditAttribute.REASON_CODE));
    }

    @Test
    void deniesTrustedCallerIntrospectingCrossTenantClient() {
        boolean allowed = policy().allows(CALLER, OTHER_TENANT_CLIENT);

        assertFalse(allowed);
        IamAuditEvent event = auditEvents.get(0);
        assertEquals(IamAuditEventResult.DENIED, event.result());
        assertEquals(ApolloIntrospectionScopeOutcome.TENANT_MISMATCH.name(),
                event.attributes().get(IamAuditAttribute.REASON_CODE));
        assertEquals("zj-platform", event.tenantId().value());
    }

    @Test
    void auditRecordKeepsCallerAndTargetWithoutTokenValue() {
        policy().allows(CALLER, SAME_TENANT_CLIENT);

        IamAuditEvent event = auditEvents.get(0);
        assertEquals("INTROSPECTION_CROSS_CLIENT", event.type().name());
        assertEquals(CALLER, event.clientId());
        assertEquals(SAME_TENANT_CLIENT, event.attributes().get(IamAuditAttribute.TARGET_CLIENT_REFERENCE));
        assertEquals("ALLOW", event.attributes().get(IamAuditAttribute.POLICY_DECISION));
        assertNull(event.actorRef());
    }

    @Test
    void callerOutsideTrustedListFallsBackToDefaultSameClientScope() {
        boolean foreign = policy().allows(THIRD_PARTY, SAME_TENANT_CLIENT);
        boolean own = policy().allows(THIRD_PARTY, THIRD_PARTY);

        assertFalse(foreign);
        assertTrue(own);
        assertTrue(auditEvents.isEmpty());
        assertEquals(0, rateLimitChecks.get());
    }

    @Test
    void trustedCallerIntrospectingOwnTokenSkipsScopeDecisionAndAudit() {
        assertTrue(policy().allows(CALLER, CALLER));

        assertTrue(auditEvents.isEmpty());
        assertEquals(0, rateLimitChecks.get());
    }

    @Test
    void clientAllowListNarrowsScopeBelowSameTenant() {
        properties.setClientAllowList(Collections.singletonList(OTHER_TENANT_CLIENT));

        assertTrue(policy().allows(CALLER, OTHER_TENANT_CLIENT));
        assertFalse(policy().allows(CALLER, SAME_TENANT_CLIENT));

        assertEquals(ApolloIntrospectionScopeOutcome.CLIENT_ALLOW_LIST.name(),
                auditEvents.get(0).attributes().get(IamAuditAttribute.REASON_CODE));
        assertEquals(ApolloIntrospectionScopeOutcome.OUTSIDE_SCOPE.name(),
                auditEvents.get(1).attributes().get(IamAuditAttribute.REASON_CODE));
    }

    @Test
    void deniesWhenTargetClientHasNoRegisteredTenant() {
        assertFalse(policy().allows(CALLER, THIRD_PARTY));

        assertEquals(ApolloIntrospectionScopeOutcome.UNKNOWN_CLIENT.name(),
                auditEvents.get(0).attributes().get(IamAuditAttribute.REASON_CODE));
    }

    @Test
    void deniesUnknownTargetClientWithoutThrowing() {
        assertFalse(policy().allows(CALLER, "not-registered-client"));

        assertEquals(ApolloIntrospectionScopeOutcome.UNKNOWN_CLIENT.name(),
                auditEvents.get(0).attributes().get(IamAuditAttribute.REASON_CODE));
    }

    @Test
    void deniesCrossClientIntrospectionWhenRateLimited() {
        rateLimitAllows = false;

        assertFalse(policy().allows(CALLER, SAME_TENANT_CLIENT));

        assertEquals(ApolloIntrospectionScopeOutcome.RATE_LIMITED.name(),
                auditEvents.get(0).attributes().get(IamAuditAttribute.REASON_CODE));
    }

    @Test
    void auditFailureDoesNotChangeScopeDecision() {
        ApolloTenantIntrospectionScopePolicy policy = new ApolloTenantIntrospectionScopePolicy(
                clientRepository(), properties, callerClientId -> true, new ApolloIntrospectionAuditRecorder(event -> {
                    throw new IllegalStateException("audit store unavailable");
                }));

        assertTrue(policy.allows(CALLER, SAME_TENANT_CLIENT));
    }

    @Test
    void unexpectedFailureIsFailClosed() {
        ApolloTenantIntrospectionScopePolicy policy = new ApolloTenantIntrospectionScopePolicy(
                clientId -> {
                    throw new IllegalStateException("repository unavailable");
                }, properties, callerClientId -> true, new ApolloIntrospectionAuditRecorder(auditEvents::add));

        assertFalse(policy.allows(CALLER, SAME_TENANT_CLIENT));
    }

    private ApolloTenantIntrospectionScopePolicy policy() {
        return new ApolloTenantIntrospectionScopePolicy(clientRepository(), properties, callerClientId -> {
            rateLimitChecks.incrementAndGet();
            return rateLimitAllows;
        }, new ApolloIntrospectionAuditRecorder(auditEvents::add));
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
        Map<String, Object> attributes = tenantId == null
                ? Collections.emptyMap() : Collections.singletonMap("tenant_id", tenantId);
        clients.put(clientId, RegisteredClient.builder(clientId).attributes(attributes).build());
    }
}
