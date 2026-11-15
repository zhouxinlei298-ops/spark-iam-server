package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.client.DefaultClientSecretVerifier;
import com.github.sparkzxl.iam.server.client.InMemoryRegisteredClientRepository;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.auth.ClientSecretPostAuthenticationProvider;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventPublisher;
import com.github.sparkzxl.iam.server.revocation.TokenIntrospectionHandler;
import com.github.sparkzxl.iam.server.token.AccessToken;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.InMemoryAuthorizationService;
import com.github.sparkzxl.iam.server.token.storage.AuthorizationStorageProjection;
import com.github.sparkzxl.iam.spring.web.server.AuthorizationServerWebCoreInfrastructureFactory;
import com.github.sparkzxl.iam.spring.web.server.client.ClientAuthenticationTransport;
import com.github.sparkzxl.iam.spring.web.server.extension.ServletProtocolConverterFactory;
import com.github.sparkzxl.iam.spring.web.server.mvc.OAuth2TokenIntrospectionEndpointController;
import com.github.sparkzxl.iam.spring.web.server.token.IntrospectionEndpointRenderer;
import com.github.sparkzxl.oauth.bootstrap.config.ApolloProtocolFailureRenderingConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.shared.contract.application.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 宿主内省端点契约测试。
 *
 * <p>用宿主真实的响应策略（含 {@code tenant_id} / {@code aud} 扩展注册）、真实的框架内省端点与范围策略，
 * 覆盖 RFC 7662 §8.2 / §8.3 的正向与负向矩阵：范围外、跨租户、未知、过期、撤销一律
 * {@code 200 + active:false} 且与未知令牌不可区分；认证失败 401 且不泄漏存在性；响应不含令牌原文、
 * 禁止缓存；授权输入只来自已认证调用方与登记数据。</p>
 *
 * <p>不启动 Spring 容器：直接装配端点与策略，避免把测试变成装配测试。真实 dev 联调仍按计划由
 * IAM 侧发起，本测试是本地可重复的契约证据。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
class ApolloIntrospectionHttpContractTest {

    private static final String TRUSTED_CALLER = "apollo-iam-server-introspect";
    private static final String TRUSTED_SECRET = "trusted-secret";
    private static final String SAME_CLIENT = "third-party-client";
    private static final String SAME_CLIENT_SECRET = "third-party-secret";
    private static final String CROSS_TENANT_CLIENT = "other-tenant-client";
    private static final String TENANT_A = "zj-platform";
    private static final String TENANT_B = "other-platform";
    private static final String RESOURCE = "https://api.example.com/orders";

    @Test
    void trustedCallerGetsTenantAudienceAndSubjectForExposableTarget() {
        Fixture fixture = new Fixture();
        fixture.saveAuthorization(SAME_CLIENT, TENANT_A, "token-same-tenant", RESOURCE, false);

        Map<String, Object> body = fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET, "token-same-tenant");

        assertEquals(Boolean.TRUE, body.get("active"));
        assertEquals(SAME_CLIENT, body.get("client_id"));
        assertEquals(TENANT_A, body.get("tenant_id"));
        assertEquals(RESOURCE, body.get("aud"));
        assertEquals("user-1", body.get("sub"));
        assertEquals("openid profile", body.get("scope"));
        assertFalse(body.containsKey("token"));
        assertFalse(String.valueOf(body).contains("token-same-tenant"));
    }

    @Test
    void sameClientCallerKeepsFrameworkDefaultScope() {
        Fixture fixture = new Fixture();
        fixture.saveAuthorization(SAME_CLIENT, TENANT_A, "token-own", RESOURCE, false);

        Map<String, Object> body = fixture.introspect(SAME_CLIENT, SAME_CLIENT_SECRET, "token-own");

        assertEquals(Boolean.TRUE, body.get("active"));
        // 非受信调用方不获得宿主扩展字段，响应形态与历史行为一致。
        assertFalse(body.containsKey("tenant_id"));
        assertFalse(body.containsKey("aud"));
    }

    @Test
    void outOfScopeUnknownExpiredAndRevokedLookIdentical() {
        Fixture fixture = new Fixture();
        fixture.saveAuthorization(CROSS_TENANT_CLIENT, TENANT_B, "token-other-tenant", RESOURCE, false);
        fixture.saveAuthorization(SAME_CLIENT, TENANT_A, "token-expired", RESOURCE, true);
        fixture.saveAuthorization(SAME_CLIENT, TENANT_A, "token-revoked", RESOURCE, false);
        fixture.revoke("token-revoked");

        Map<String, Object> crossTenant = fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET,
                "token-other-tenant");
        Map<String, Object> expired = fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET, "token-expired");
        Map<String, Object> revoked = fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET, "token-revoked");
        Map<String, Object> unknown = fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET, "token-unknown");

        assertEquals(Collections.singletonMap("active", Boolean.FALSE), crossTenant);
        assertEquals(crossTenant, expired, "过期令牌必须与范围外不可区分");
        assertEquals(crossTenant, revoked, "已撤销令牌必须与范围外不可区分");
        assertEquals(crossTenant, unknown, "未知令牌必须与范围外不可区分");
    }

    @Test
    void crossTenantIntrospectionIsRejectedEvenForTrustedCallers() {
        Fixture fixture = new Fixture();
        fixture.saveAuthorization(CROSS_TENANT_CLIENT, TENANT_B, "token-cross-tenant", RESOURCE, false);

        Map<String, Object> body = fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET, "token-cross-tenant");

        assertEquals(Collections.singletonMap("active", Boolean.FALSE), body);
    }

    @Test
    void untrustedCallerFallsBackToSameClientSemantics() {
        Fixture fixture = new Fixture();
        fixture.profiles.put(TRUSTED_CALLER, fixture.snapshot("another-caller", false, false));
        fixture.saveAuthorization(SAME_CLIENT, TENANT_A, "token-1", RESOURCE, false);

        Map<String, Object> body = fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET, "token-1");

        assertEquals(Collections.singletonMap("active", Boolean.FALSE), body);
    }

    @Test
    void onlyExposableTargetsAreIntrospectableForTrustedCallers() {
        Fixture fixture = new Fixture();
        fixture.profiles.put(SAME_CLIENT, fixture.snapshot(SAME_CLIENT, false, false));
        fixture.profiles.put("allowed-client", fixture.snapshot("allowed-client", false, true));
        fixture.saveAuthorization(SAME_CLIENT, TENANT_A, "token-not-listed", RESOURCE, false);
        fixture.saveAuthorization("allowed-client", TENANT_A, "token-listed", RESOURCE, false);

        assertEquals(Collections.singletonMap("active", Boolean.FALSE),
                fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET, "token-not-listed"));
        assertEquals(Boolean.TRUE,
                fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET, "token-listed").get("active"));
    }

    @Test
    void rateLimitedCrossClientIntrospectionStaysInactiveWithoutLeakingExistence() {
        Fixture fixture = new Fixture();
        fixture.rateLimiter.allowed = false;
        fixture.saveAuthorization(SAME_CLIENT, TENANT_A, "token-rate-limited", RESOURCE, false);

        Map<String, Object> body = fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET, "token-rate-limited");

        assertEquals(Collections.singletonMap("active", Boolean.FALSE), body);
        assertTrue(fixture.auditOutcomes.contains(ApolloIntrospectionScopeOutcome.RATE_LIMITED));
    }

    @Test
    void crossClientDecisionsAreAuditedWithoutTokenContent() {
        Fixture fixture = new Fixture();
        fixture.saveAuthorization(SAME_CLIENT, TENANT_A, "token-audit", RESOURCE, false);

        fixture.introspect(TRUSTED_CALLER, TRUSTED_SECRET, "token-audit");

        assertEquals(Collections.singletonList(ApolloIntrospectionScopeOutcome.CLIENT_ALLOW_LIST),
                fixture.auditOutcomes);
        assertTrue(fixture.auditedTargets.contains(SAME_CLIENT));
        assertFalse(fixture.auditedTargets.contains("token-audit"));
    }

    @Test
    void failedClientAuthenticationReturns401WithoutRevealingExistence() {
        Fixture fixture = new Fixture();
        fixture.saveAuthorization(SAME_CLIENT, TENANT_A, "token-auth", RESOURCE, false);

        MockHttpServletRequest request = request(TRUSTED_CALLER, "wrong-secret");
        request.addParameter("token", "token-auth");
        ResponseEntity<Map<String, Object>> response = fixture.controller.introspect(request);

        assertEquals(401, response.getStatusCodeValue());
        assertEquals("invalid_client", response.getBody().get("error"));
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertFalse(String.valueOf(response.getBody()).contains("token-auth"));
    }

    @Test
    void noStoreHeadersAreAlwaysPresentAndTokenValueIsNeverEchoed() {
        Fixture fixture = new Fixture();
        fixture.saveAuthorization(SAME_CLIENT, TENANT_A, "token-headers", RESOURCE, false);

        MockHttpServletRequest request = request(TRUSTED_CALLER, TRUSTED_SECRET);
        request.addParameter("token", "token-headers");
        ResponseEntity<Map<String, Object>> response = fixture.controller.introspect(request);

        assertEquals(200, response.getStatusCodeValue());
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertEquals("no-cache", response.getHeaders().getFirst("Pragma"));
        assertNull(response.getBody().get("token"));
        assertFalse(String.valueOf(response.getBody()).contains("token-headers"));
    }

    private static MockHttpServletRequest request(String clientId, String clientSecret) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/oauth/introspect");
        request.addParameter("client_id", clientId);
        request.addParameter("client_secret", clientSecret);
        return request;
    }

    /**
     * 端点装配夹具：宿主策略 + 宿主扩展字段 + 真实框架端点。
     */
    private static final class Fixture {

        private final InMemoryAuthorizationService authorizationService = new InMemoryAuthorizationService();
        private final InMemoryRegisteredClientRepository clients;
        private final ApolloIntrospectionScopeProperties properties = properties();
        private final Map<String, ApplicationProtocolProfileSnapshot> profiles = new java.util.HashMap<>();
        private final RecordingRateLimiter rateLimiter = new RecordingRateLimiter();
        private final RecordingAuditRecorder audit = new RecordingAuditRecorder();
        private final List<ApolloIntrospectionScopeOutcome> auditOutcomes;
        private final List<String> auditedTargets;
        private final OAuth2TokenIntrospectionEndpointController controller;

        private Fixture() {
            this.clients = new InMemoryRegisteredClientRepository(Arrays.asList(
                    client(TRUSTED_CALLER, TRUSTED_SECRET, TENANT_A),
                    client(SAME_CLIENT, SAME_CLIENT_SECRET, TENANT_A),
                    client(CROSS_TENANT_CLIENT, "cross-tenant-secret", TENANT_B),
                    client("allowed-client", "allowed-secret", TENANT_A)));
            this.auditOutcomes = audit.outcomes;
            profiles.put(TRUSTED_CALLER, snapshot(TRUSTED_CALLER, true, false));
            profiles.put(SAME_CLIENT, snapshot(SAME_CLIENT, false, true));
            profiles.put(CROSS_TENANT_CLIENT, snapshot(CROSS_TENANT_CLIENT, false, false));
            profiles.put("allowed-client", snapshot("allowed-client", false, true));
            this.auditedTargets = audit.targets;
            ApolloTenantIntrospectionScopePolicy scopePolicy = new ApolloTenantIntrospectionScopePolicy(
                    clients, properties, rateLimiter, audit, id -> Optional.ofNullable(profiles.get(id)));
            TokenIntrospectionHandler handler = new TokenIntrospectionHandler(
                    authorizationService, null, scopePolicy);
            handler.setFieldContributor(new ApolloIntrospectionFieldContributor(clients, properties, id -> Optional.ofNullable(profiles.get(id))));
            IamResponsePoliciesHolder holder = new IamResponsePoliciesHolder();
            this.controller = new OAuth2TokenIntrospectionEndpointController(handler,
                    new ClientSecretPostAuthenticationProvider(clients, new DefaultClientSecretVerifier(false, true)),
                    ServletProtocolConverterFactory.standard(
                            Collections.singleton(ClientAuthenticationTransport.CLIENT_SECRET_POST))
                            .clientAuthenticationRequestConverter(),
                    AuthorizationServerEventPublisher.NO_OP,
                    new IntrospectionEndpointRenderer(holder.policies()),
                    AuthorizationServerWebCoreInfrastructureFactory.tokenEndpointRenderer(holder.policies()));
        }

        private ApplicationProtocolProfileSnapshot snapshot(String appId, boolean trusted, boolean exposable) {
            return new ApplicationProtocolProfileSnapshot(appId, "tenant", ApplicationProtocolProfileType.APOLLO_PROJECTED,
                    1L, Collections.emptyList(), trusted, exposable);
        }

        private void saveAuthorization(String clientId, String tenantId, String token,
                                       String resource, boolean expired) {
            Instant now = Instant.now();
            Instant expiresAt = expired ? now.minusSeconds(60) : now.plusSeconds(600);
            Map<String, Object> attributes = new LinkedHashMap<>();
            attributes.put(AuthorizationStorageProjection.AUTHORIZED_RESOURCE, resource);
            Authorization authorization = new Authorization(
                    java.util.UUID.randomUUID().toString(), null, clientId, "user-1",
                    identity(), OAuth2Grant.AUTHORIZATION_CODE, set("openid", "profile"),
                    new AccessToken(token, now, expiresAt, false),
                    null, now, attributes);
            authorizationService.save(authorization);
        }

        private void revoke(String token) {
            Authorization authorization = authorizationService.findByToken(token)
                    .orElseThrow(() -> new AssertionError("authorization must exist: " + token));
            AccessToken invalidated = new AccessToken(token, authorization.accessToken().issuedAt(),
                    authorization.accessToken().expiresAt(), true);
            authorizationService.save(new Authorization(authorization.id(), authorization.tokenFamilyId(),
                    authorization.registeredClientId(), authorization.principalName(), authorization.identity(),
                    authorization.grantType(), authorization.authorizedScopes(), invalidated,
                    authorization.refreshToken(), authorization.issuedAt(), authorization.attributes()));
        }

        private Map<String, Object> introspect(String clientId, String clientSecret, String token) {
            MockHttpServletRequest request = request(clientId, clientSecret);
            request.addParameter("token", token);
            ResponseEntity<Map<String, Object>> response = controller.introspect(request);
            assertEquals(200, response.getStatusCodeValue(), String.valueOf(response.getBody()));
            return response.getBody();
        }

        private static AuthenticatedIdentity identity() {
            return new AuthenticatedIdentity(new IdentityPrincipal("user-1", "alice", "Alice",
                    "alice@example.com", null, Collections.<String, Object>emptyMap()),
                    Collections.emptySet(), Instant.now(), Collections.<String, Object>emptyMap());
        }

        private static RegisteredClient client(String clientId, String secret, String tenantId) {
            return RegisteredClient.builder(clientId)
                    .clientSecretHash(DefaultClientSecretVerifier.sha256(secret))
                    .clientAuthenticationMethod("client_secret_post")
                    .attributes(Collections.<String, Object>singletonMap("tenant_id", tenantId))
                    .build();
        }

        private static ApolloIntrospectionScopeProperties properties() {
            ApolloIntrospectionScopeProperties properties = new ApolloIntrospectionScopeProperties();
            properties.setEnabled(true);
            return properties;
        }

        @SafeVarargs
        private static <T> Set<T> set(T... values) {
            return new LinkedHashSet<T>(Arrays.asList(values));
        }
    }

    /**
     * 宿主响应策略持有者：复用生产装配中的扩展注册表。
     */
    private static final class IamResponsePoliciesHolder {

        private com.github.sparkzxl.iam.core.response.contract.IamResponsePolicies policies;

        private com.github.sparkzxl.iam.core.response.contract.IamResponsePolicies policies() {
            if (policies == null) {
                ApolloProtocolFailureRenderingConfiguration configuration =
                        new ApolloProtocolFailureRenderingConfiguration();
                // 生产装配里策略把错误目录与内省扩展注册表组合在一起；测试沿用同一来源。
                policies = configuration.apolloIamResponsePolicies(
                        configuration.apolloProtocolErrorCatalog());
            }
            return policies;
        }
    }

    /**
     * 限流替身：默认放行，可切换为超限。
     */
    private static final class RecordingRateLimiter implements ApolloIntrospectionRateLimiter {

        private boolean allowed = true;

        @Override
        public boolean allow(String callerClientId) {
            return allowed;
        }
    }

    /**
     * 审计替身：只记录判定结果与目标 client，不接收令牌原文。
     */
    private static final class RecordingAuditRecorder extends ApolloIntrospectionAuditRecorder {

        private final List<ApolloIntrospectionScopeOutcome> outcomes =
                new java.util.ArrayList<ApolloIntrospectionScopeOutcome>();
        private final List<String> targets = new java.util.ArrayList<String>();

        private RecordingAuditRecorder() {
            super(com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher.NO_OP);
        }

        @Override
        public void record(String callerClientId, String callerTenantId, String tokenClientId,
                           String tokenTenantId, ApolloIntrospectionScopeOutcome outcome) {
            outcomes.add(outcome);
            targets.add(tokenClientId);
        }
    }
}
