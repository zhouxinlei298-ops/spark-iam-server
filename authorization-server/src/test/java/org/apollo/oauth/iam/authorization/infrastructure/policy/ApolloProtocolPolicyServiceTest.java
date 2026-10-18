package org.apollo.oauth.iam.authorization.infrastructure.policy;

import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.server.policy.DefaultProtocolPolicyChain;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicy;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyChain;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyEvent;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Apollo协议策略服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-15
 */
class ApolloProtocolPolicyServiceTest {

    @AfterEach
    void clearContext() {
        OauthContextHolder.clear();
    }

    @Test
    void disabledPolicyKeepsLegacyAllowBehavior() {
        ApolloProtocolPolicyProperties properties = allowedClientProperties();
        properties.setEnabled(false);
        ApolloProtocolPolicyService service = new ApolloProtocolPolicyService(properties, denyingChain());

        assertFalse(service.evaluateClient(client("client-a", "none")).isDenied());
    }

    @Test
    void clientOutsideAllowlistDoesNotEnterNewAdmissionPath() {
        ApolloProtocolPolicyService service =
                new ApolloProtocolPolicyService(allowedClientProperties(), denyingChain());

        assertFalse(service.evaluateClient(client("client-b", "none")).isDenied());
    }

    @Test
    void shadowModeRecordsDifferenceWithoutDenying() {
        ApolloProtocolPolicyProperties properties = allowedClientProperties();
        properties.setEnabled(false);
        properties.setShadowEnabled(true);
        ApolloProtocolPolicyService service = new ApolloProtocolPolicyService(properties, denyingChain());

        ApolloPolicyDecision decision = service.evaluateClient(client("client-a", "none"));

        assertFalse(decision.isDenied());
        assertTrue(decision.isShadowDifference());
        assertEquals("invalid_client", decision.errorCode());
    }

    @Test
    void enforcedPolicyDenialPublishesReliableAuditEvent() {
        ArrayList<IamAuditEvent> events = new ArrayList<>();
        ApolloProtocolPolicyService service = new ApolloProtocolPolicyService(
                allowedClientProperties(), denyingChain(), events::add);

        ApolloPolicyDecision decision = service.evaluateClient(client("client-a", "client_secret_post"));

        assertTrue(decision.isDenied());
        assertEquals(1, events.size());
        assertEquals(IamAuditEventType.POLICY_DENIED, events.get(0).type());
        assertEquals("client-a", events.get(0).clientId());
        assertEquals("test-policy", events.get(0).attributes().get(
                com.github.sparkzxl.iam.core.audit.IamAuditAttribute.POLICY_ID));
        assertEquals("CLIENT_ADMISSION", events.get(0).attributes().get(
                com.github.sparkzxl.iam.core.audit.IamAuditAttribute.POLICY_EVENT));
        assertEquals("DENIED", events.get(0).attributes().get(
                com.github.sparkzxl.iam.core.audit.IamAuditAttribute.POLICY_DECISION));
        assertEquals("apollo_protocol_policy_chain", events.get(0).attributes().get(
                com.github.sparkzxl.iam.core.audit.IamAuditAttribute.POLICY_EFFECTIVE_SOURCES));
    }

    @Test
    void enforcedPolicyDenialDoesNotAllowWhenReliableAuditWriteFails() {
        ApolloProtocolPolicyService service = new ApolloProtocolPolicyService(
                allowedClientProperties(), denyingChain(), event -> {
            throw new IllegalStateException("audit outbox unavailable");
        });

        assertThrows(IllegalStateException.class,
                () -> service.evaluateClient(client("client-a", "client_secret_post")));
    }

    @Test
    void activePolicyUsesTypedRequestDomain() {
        bindClientContext("tenant-a");
        ApolloProtocolPolicyService service = new ApolloProtocolPolicyService(
                allowedClientProperties(), new DefaultProtocolPolicyChain(Collections.singletonList(
                new ApolloTenantConsistencyPolicy())));

        assertFalse(service.evaluateSso("tenant-a").isDenied());
        assertTrue(service.evaluateSso("tenant-b").isDenied());
    }

    @Test
    void publicClientPkcePolicyAllowsS256OnlyAndDeniesWeakerConfiguration() {
        ApolloPublicClientPkcePolicy policy = new ApolloPublicClientPkcePolicy();

        assertTrue(policy.evaluate(request(safePublicClient())).isAllowed());

        RegisteredClient unsafe = RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("none")
                .clientSecretHash("secret-hash")
                .requirePkce(Boolean.TRUE)
                .codeChallengeMethods(Collections.singleton("S256"))
                .grantTypes(Collections.singleton(OAuth2Grant.AUTHORIZATION_CODE))
                .responseTypes(Collections.singleton("code"))
                .build();
        ProtocolPolicyDecision decision = policy.evaluate(request(unsafe));

        assertFalse(decision.isAllowed());
        assertEquals("invalid_client", decision.errorCode());
    }

    @Test
    void privateKeyJwtRequiresJwksOrHttpsJwksUri() {
        ApolloPrivateKeyJwtPolicy policy = new ApolloPrivateKeyJwtPolicy();

        RegisteredClient withKeys = privateKeyJwtClient(Collections.singletonMap(
                "keys", Collections.singletonList(Collections.singletonMap("kty", "RSA"))));
        RegisteredClient withUri = RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("private_key_jwt")
                .clientSecretHash("secret-hash")
                .jwksUri("https://keys.example.com/jwks.json")
                .build();

        assertTrue(policy.evaluate(request(withKeys)).isAllowed());
        assertTrue(policy.evaluate(request(withUri)).isAllowed());
        assertFalse(policy.evaluate(request(privateKeyJwtClient(null))).isAllowed());

        RegisteredClient insecureUri = RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("private_key_jwt")
                .clientSecretHash("secret-hash")
                .jwksUri("http://keys.example.com/jwks.json")
                .build();
        assertFalse(policy.evaluate(request(insecureUri)).isAllowed());
    }

    @Test
    void missingPolicyChainFailsAssemblyInsteadOfAllowing() {
        assertThrows(NullPointerException.class,
                () -> new ApolloProtocolPolicyService(allowedClientProperties(), null));
    }

    @Test
    void extensionGrantsRequireConfidentialClientAndExplicitAdmission() {
        ApolloProtocolPolicyProperties properties = allowedClientProperties();
        properties.getAllowedExtensionGrants().add("extension_password");
        ApolloExtensionGrantAdmissionPolicy policy = new ApolloExtensionGrantAdmissionPolicy(properties);
        RegisteredClient admitted = RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("client_secret_post")
                .clientSecretHash("secret-hash")
                .grantTypes(Collections.singleton(OAuth2Grant.of("extension_password")))
                .build();

        assertTrue(policy.evaluate(request(admitted)).isAllowed());

        RegisteredClient publicClient = RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("none")
                .grantTypes(Collections.singleton(OAuth2Grant.of("extension_password")))
                .build();
        assertFalse(policy.evaluate(request(publicClient)).isAllowed());

        RegisteredClient unadmitted = RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("client_secret_post")
                .clientSecretHash("secret-hash")
                .grantTypes(Collections.singleton(OAuth2Grant.of("token-exchange")))
                .build();
        ProtocolPolicyDecision decision = policy.evaluate(request(unadmitted));

        assertFalse(decision.isAllowed());
        assertEquals("unauthorized_client", decision.errorCode());
    }

    @Test
    void flowResumeGuardFailsClosedWhenActivePolicyDenies() {
        ProtocolPolicy denyResume = new ProtocolPolicy() {
            @Override
            public String id() {
                return "test-deny-resume";
            }

            @Override
            public boolean supports(ProtocolPolicyEvent event) {
                return ProtocolPolicyEvent.FLOW_RESUME.equals(event);
            }

            @Override
            public ProtocolPolicyDecision evaluate(ProtocolPolicyRequest request) {
                return ProtocolPolicyDecision.deny(id(), "cross_tenant_denied", "denied");
            }
        };
        ApolloFlowResumePolicyGuard guard = new ApolloFlowResumePolicyGuard(
                new ApolloProtocolPolicyService(allowedClientProperties(),
                        new DefaultProtocolPolicyChain(Collections.singletonList(denyResume))));

        AuthorizationServerException exception = assertThrows(AuthorizationServerException.class,
                () -> guard.check(client("client-a", "client_secret_post")));

        assertEquals("cross_tenant_denied", exception.code());
    }

    private ApolloProtocolPolicyProperties allowedClientProperties() {
        ApolloProtocolPolicyProperties properties = new ApolloProtocolPolicyProperties();
        properties.setEnabled(true);
        properties.setAllowedClients(Collections.singleton("client-a"));
        return properties;
    }

    private ProtocolPolicyChain denyingChain() {
        return request -> ProtocolPolicyDecision.deny("test-policy", "invalid_client", "denied");
    }

    private RegisteredClient client(String clientId, String authenticationMethod) {
        return RegisteredClient.builder(clientId)
                .clientAuthenticationMethod(authenticationMethod)
                .attributes(Collections.singletonMap("tenant_id", "tenant-a"))
                .build();
    }

    private RegisteredClient safePublicClient() {
        return RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("none")
                .requirePkce(Boolean.TRUE)
                .codeChallengeMethods(Collections.singleton("S256"))
                .grantTypes(Collections.singleton(OAuth2Grant.AUTHORIZATION_CODE))
                .responseTypes(Collections.singleton("code"))
                .build();
    }

    private RegisteredClient privateKeyJwtClient(Map<String, Object> jwks) {
        return RegisteredClient.builder("client-a")
                .clientAuthenticationMethod("private_key_jwt")
                .clientSecretHash("secret-hash")
                .jwks(jwks)
                .build();
    }

    private ProtocolPolicyRequest request(RegisteredClient client) {
        return ProtocolPolicyRequest.of(ProtocolPolicyEvent.CLIENT_ADMISSION,
                client.clientId(), TenantId.of("tenant-a"), client, attributes());
    }

    private Map<String, Object> attributes() {
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("expectedTenantId", "tenant-a");
        return attributes;
    }

    private void bindClientContext(String tenantId) {
        OauthContextHolder.bindDirect(OauthContext.of("client-a",
                        OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                .withAttribute("tenantId", tenantId)
                .withTenantId(TenantId.of(tenantId)));
    }
}
