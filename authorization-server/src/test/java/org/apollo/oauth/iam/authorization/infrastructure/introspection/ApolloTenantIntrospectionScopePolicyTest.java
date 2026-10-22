package org.apollo.oauth.iam.authorization.infrastructure.introspection;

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
    private static final String RESOURCE = "https://api.example.com/orders";

    private final Map<String, RegisteredClient> clients = new HashMap<>();
    private final List<IamAuditEvent> auditEvents = new ArrayList<>();
    private final AtomicInteger rateLimitChecks = new AtomicInteger();

    private ApolloIntrospectionScopeProperties properties;
    private boolean rateLimitAllows = true;
    private boolean rateLimitUnavailable;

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
    void distinguishesUnavailableRateLimiterFromActualRateLimitWhileFailingClosed() {
        rateLimitUnavailable = true;

        assertFalse(policy().allows(CALLER, SAME_TENANT_CLIENT));

        assertEquals(ApolloIntrospectionScopeOutcome.RATE_LIMITER_UNAVAILABLE.name(),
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
        return new ApolloTenantIntrospectionScopePolicy(clientRepository(), properties,
                new ApolloIntrospectionRateLimiter() {
                    @Override
                    public boolean allow(String callerClientId) {
                        rateLimitChecks.incrementAndGet();
                        return rateLimitAllows;
                    }

                    @Override
                    public ApolloIntrospectionRateLimitDecision check(String callerClientId) {
                        rateLimitChecks.incrementAndGet();
                        if (rateLimitUnavailable) {
                            return ApolloIntrospectionRateLimitDecision.unavailableDecision();
                        }
                        return rateLimitAllows
                                ? ApolloIntrospectionRateLimitDecision.allow()
                                : ApolloIntrospectionRateLimitDecision.rateLimited();
                    }
                }, new ApolloIntrospectionAuditRecorder(auditEvents::add));
    }

    @Test
    void callerAudienceMatchIsOffByDefaultEvenWhenCallerIsBoundToTheResource() {
        registerClient(CALLER, "t1");
        registerClient(OTHER_TENANT_CLIENT, "t2");

        assertFalse(policy().allows(context(CALLER, OTHER_TENANT_CLIENT, RESOURCE)),
                "缺省关闭时仍按同租户判定，跨租户拒绝");
    }

    @Test
    void callerBoundToTheTokenResourceMayIntrospectAcrossTenants() {
        registerClient(CALLER, "t1");
        registerClient(OTHER_TENANT_CLIENT, "t2");
        properties.setCallerAudienceMatch(true);

        assertTrue(policyWithBindings(CALLER, Collections.singletonList(RESOURCE))
                .allows(context(CALLER, OTHER_TENANT_CLIENT, RESOURCE)));
        assertEquals(ApolloIntrospectionScopeOutcome.CALLER_AUDIENCE_MATCH.name(),
                lastAuditReason());
    }

    @Test
    void callerWithoutTheBindingStaysRejectedAndIsAudited() {
        registerClient(CALLER, "t1");
        registerClient(OTHER_TENANT_CLIENT, "t2");
        properties.setCallerAudienceMatch(true);

        assertFalse(policyWithBindings(CALLER, Collections.singletonList("https://other.example.com"))
                .allows(context(CALLER, OTHER_TENANT_CLIENT, RESOURCE)));
        assertEquals(ApolloIntrospectionScopeOutcome.AUDIENCE_MISMATCH.name(), lastAuditReason());
    }

    @Test
    void tokensWithoutAuthorizedResourceAreNeverMatchedByAudience() {
        registerClient(CALLER, "t1");
        registerClient(OTHER_TENANT_CLIENT, "t2");
        properties.setCallerAudienceMatch(true);

        assertFalse(policyWithBindings(CALLER, Collections.singletonList(RESOURCE))
                .allows(context(CALLER, OTHER_TENANT_CLIENT, null)),
                "令牌未携带 resource 时没有受众事实可匹配，必须拒绝");
    }

    @Test
    void explicitClientAllowListStaysAuthoritativeOverAudienceMatch() {
        registerClient(CALLER, "t1");
        registerClient(OTHER_TENANT_CLIENT, "t2");
        properties.setCallerAudienceMatch(true);
        properties.setClientAllowList(Collections.singletonList("allowed-client"));

        assertFalse(policyWithBindings(CALLER, Collections.singletonList(RESOURCE))
                        .allows(context(CALLER, OTHER_TENANT_CLIENT, RESOURCE)),
                "allow-list 是更紧的分区，受众匹配不得把它放宽");
    }

    private com.github.sparkzxl.iam.server.revocation.TokenIntrospectionScopeContext context(
            String callerClientId, String tokenClientId, String authorizedResource) {
        return new com.github.sparkzxl.iam.server.revocation.TokenIntrospectionScopeContext(
                callerClientId, tokenClientId, authorizedResource, Collections.singleton("read"));
    }

    /**
     * 构造带绑定读取的策略：调用方自身绑定给定资源集合。
     */
    private ApolloTenantIntrospectionScopePolicy policyWithBindings(String callerClientId,
                                                                   List<String> boundResources) {
        List<org.apollo.oauth.administration.shared.contract.application.ApplicationResourceBindingSnapshot>
                bindings = new ArrayList<>();
        for (String resource : boundResources) {
            bindings.add(new org.apollo.oauth.administration.shared.contract.application
                    .ApplicationResourceBindingSnapshot(resource, null, 1L));
        }
        org.apollo.oauth.administration.shared.contract.application.ApplicationProtocolProfileSnapshot snapshot =
                new org.apollo.oauth.administration.shared.contract.application.ApplicationProtocolProfileSnapshot(
                        callerClientId, "t1",
                        org.apollo.oauth.administration.shared.contract.application
                                .ApplicationProtocolProfileType.APOLLO_PROJECTED, 1L, bindings);
        return new ApolloTenantIntrospectionScopePolicy(clientRepository(), properties,
                callerClientId1 -> true, new ApolloIntrospectionAuditRecorder(auditEvents::add),
                appId -> callerClientId.equals(appId)
                        ? java.util.Optional.of(snapshot) : java.util.Optional.empty());
    }

    private String lastAuditReason() {
        assertFalse(auditEvents.isEmpty(), "范围判定必须留审计");
        return String.valueOf(auditEvents.get(auditEvents.size() - 1).attributes()
                .get(IamAuditAttribute.REASON_CODE));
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
