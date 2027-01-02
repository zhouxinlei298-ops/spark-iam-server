package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.context.OauthContextResolver;
import com.github.sparkzxl.iam.core.exception.IamFailureClassifiers;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.response.contract.IamResponsePolicies;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyChain;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision;
import com.github.sparkzxl.iam.server.routing.AuthorizationEndpointRoute;
import com.github.sparkzxl.iam.server.routing.AuthorizationEndpointRouteBuilder;
import com.github.sparkzxl.iam.server.token.InMemoryAuthorizationService;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureRenderer;
import com.github.sparkzxl.iam.spring.web.failure.ProtocolEndpointFailureContextResolver;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerEndpointSettings;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerIssuerResolver;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerUriBuilder;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;
import com.github.sparkzxl.iam.spring.web.server.context.OAuth2ContextAttributeFilter;
import com.github.sparkzxl.iam.spring.web.server.endpoint.AuthorizationEndpointRequestConverter;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationEndpointRenderers;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationErrorRenderer;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionModeResolver;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionOrchestrator;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionPageResolver;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionService;
import com.github.sparkzxl.iam.spring.web.server.interaction.InMemoryAuthorizationInteractionStore;
import com.github.sparkzxl.iam.spring.web.server.mvc.OAuth2AuthorizationEndpointController;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.servlet.http.HttpServletRequest;
import com.github.sparkzxl.oauth.administration.shared.contract.application.SparkClientSpecification;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.SparkProtocolPolicyProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.SparkProtocolPolicyService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.SparkRegisteredClientRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.SparkTokenPolicyAdapter;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.ClientTenantAdapter;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RegisteredClientSnapshotAssembler;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RegisteredClientSnapshotQueryPort;
import com.github.sparkzxl.oauth.iam.shared.context.SparkOauthContextBinder;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * ApolloAuthorizeHTTPContractIntegration测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
class SparkAuthorizeHttpContractIntegrationTest {

    private static final String CLIENT_ID = "authorize-policy-client";
    private static final String TENANT_ID = "tenant-a";
    private static final String REDIRECT_URI = "https://client.example.test/callback";

    @AfterEach
    void clearOauthContext() {
        OauthContextHolder.clear();
    }

    @Test
    void shadowPolicyKeepsAuthorizeProtocolResultUnchanged() {
        ResponseEntity<?> baseline = fixture(false, false).authorize();
        ResponseEntity<?> shadow = fixture(false, true).authorize();

        assertEquals(302, baseline.getStatusCodeValue());
        assertEquals(baseline.getStatusCodeValue(), shadow.getStatusCodeValue());
        assertAuthorizeSuccessRedirect(baseline);
        assertAuthorizeSuccessRedirect(shadow);
    }

    @Test
    void enforcedPolicyDenialReturnsStableAuthorizeErrorContract() {
        ResponseEntity<?> response = fixture(true, false).authorize();

        // 授权端点由浏览器直接访问：客户端入口错误按 AUTHORIZE_DIRECT 契约返回 400 且不带
        // WWW-Authenticate（框架 commit 0536fbef「授权端点错误按端点契约区分状态码」；token 端点仍为 401）。
        assertEquals(400, response.getStatusCodeValue());
        assertNull(response.getHeaders().getFirst("WWW-Authenticate"));
        assertNull(response.getHeaders().getFirst("Location"));
        assertTrue(response.getBody() instanceof java.util.Map);
        assertEquals(OAuth2ErrorCodes.INVALID_CLIENT,
                ((java.util.Map<?, ?>) response.getBody()).get("error"));
        assertFalse(String.valueOf(response.getBody()).contains("code="));
    }

    @Test
    void reservedTenantContractStopsAuthorizeFilterBeforeController() throws Exception {
        OAuth2ContextAttributeFilter filter = boundaryFilter(request -> Optional.of(
                OauthContext.of(CLIENT_ID, OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                        .withAttribute("tenantId", TENANT_ID)));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth/authorize");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean controllerReached = new AtomicBoolean();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> controllerReached.set(true));

        assertFalse(controllerReached.get());
        // 半租户上下文发生在进入 MVC 之前，由边界按授权端点契约渲染；
        // 异常逃逸会被容器包装并落入宿主业务信封，标准客户端无法解析。
        assertEquals(500, response.getStatus());
        assertTrue(response.getContentAsString().contains("server_error"));
        assertFalse(response.getContentAsString().contains("errorCode"));
        assertNull(OauthContextHolder.current().orElse(null));
    }

    /**
     * 事故回归：宿主客户端上下文查询在类链接期失败（NoClassDefFoundError）时，协议边界不得吞掉
     * Java Error；Error 必须交给容器处理。
     */
    @Test
    void clientContextLinkageFailurePropagatesJavaError() throws Exception {
        OAuth2ContextAttributeFilter filter = boundaryFilter(request -> {
            throw new NoClassDefFoundError(
                    "com/github/sparkzxl/oauth/administration/shared/contract/application/OAuthClientContextNotFoundException");
        });
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth/authorize");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean controllerReached = new AtomicBoolean();

        assertThrows(NoClassDefFoundError.class, () -> filter.doFilter(
                request, response, (servletRequest, servletResponse) -> controllerReached.set(true)));

        assertFalse(controllerReached.get());
        assertEquals(200, response.getStatus());
        assertTrue(response.getContentAsString().isEmpty());
    }

    private static OAuth2ContextAttributeFilter boundaryFilter(
            OauthContextResolver<HttpServletRequest> resolver) {
        return new OAuth2ContextAttributeFilter(new OauthContextManager(new SparkOauthContextBinder()), resolver,
                new IamProtocolFailureRenderer(IamFailureClassifiers.standard(), IamResponsePolicies.standard(), null),
                new ProtocolEndpointFailureContextResolver(AuthorizationServerEndpointSettings.defaults()));
    }

    private Fixture fixture(boolean enabled, boolean shadowEnabled) {
        SparkProtocolPolicyProperties properties = new SparkProtocolPolicyProperties();
        properties.setEnabled(enabled);
        properties.setShadowEnabled(shadowEnabled);
        properties.setAllowedClients(Collections.singleton(CLIENT_ID));
        ProtocolPolicyChain denyingChain = request -> ProtocolPolicyDecision.deny(
                "authorize-test-policy", OAuth2ErrorCodes.INVALID_CLIENT, "denied");
        SparkProtocolPolicyService policyService = new SparkProtocolPolicyService(properties, denyingChain);

        RegisteredClientSnapshotQueryPort snapshotQuery = mock(RegisteredClientSnapshotQueryPort.class);
        when(snapshotQuery.findByApplicationId(ApplicationId.of(CLIENT_ID)))
                .thenReturn(Optional.of(snapshot()));
        RegisteredClientRepository repository = new SparkRegisteredClientRepository(snapshotQuery,
                new RegisteredClientSnapshotAssembler(new SparkClientSpecification(),
                        new SparkTokenPolicyAdapter(), new ClientTenantAdapter()), policyService);
        AuthorizationEndpointRoute route = new AuthorizationEndpointRouteBuilder()
                .clientRepository(repository)
                .authorizationService(new InMemoryAuthorizationService())
                .build();
        AuthorizationServerWebSettings settings = AuthorizationServerWebSettings.builder().build();
        AuthorizationEndpointRequestConverter converter = new AuthorizationEndpointRequestConverter();
        AuthorizationInteractionOrchestrator orchestrator = new AuthorizationInteractionOrchestrator(
                new InMemoryAuthorizationInteractionStore(), null,
                new AuthorizationEndpointRenderers(null, null,
                        new AuthorizationErrorRenderer(IamResponsePolicies.standard())), null, route);
        return new Fixture(new OAuth2AuthorizationEndpointController(orchestrator,
                new AuthorizationInteractionService(settings,
                        new AuthorizationServerUriBuilder(new AuthorizationServerIssuerResolver()),
                        (type, request) -> java.net.URI.create("https://console.example.test/tenant/"
                                + TENANT_ID + "/auth/" + type.value().replace("_required", ""))),
                converter));
    }

    private RegisteredClientSnapshot snapshot() {
        return RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of(CLIENT_ID))
                .tenantId(TenantId.of(TENANT_ID))
                .registrationId("1")
                .applicationName("Authorize Policy Client")
                .applicationType("server")
                .clientUri("https://client.example.test")
                .applicationEnabled(true)
                .clientEnabled(true)
                .clientCredentialConfigured(true)
                .clientCredentialVerifierItem("test-client-secret-hash")
                .grantTypes(Collections.singleton(OAuth2Grant.AUTHORIZATION_CODE.value()))
                .responseTypes(Collections.singleton("code"))
                .redirectUris(Collections.singleton(REDIRECT_URI))
                .scopes(Collections.singleton("profile"))
                .pkceRequired(true)
                .codeChallengeMethod("S256")
                .authorizationCodeTtlSeconds(300L)
                .accessTokenTtlSeconds(3600L)
                .refreshTokenTtlSeconds(86400L)
                .idTokenTtlSeconds(3600L)
                .autoApprove(true)
                .build();
    }

    private void assertAuthorizeSuccessRedirect(ResponseEntity<?> response) {
        String location = response.getHeaders().getFirst("Location");
        assertNotNull(location);
        assertTrue(location.startsWith(REDIRECT_URI));
        assertFalse(location.contains("error="));
    }

    /**
     * 测试夹具。
     *
     * @author zhouxinlei
     * @since 2026-08-16
     */
    private static final class Fixture {
        private final OAuth2AuthorizationEndpointController controller;

        private Fixture(OAuth2AuthorizationEndpointController controller) {
            this.controller = controller;
        }

        private ResponseEntity<?> authorize() {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth/authorize");
            request.setAttribute("authenticated_subject", "subject-1");
            request.addParameter("client_id", CLIENT_ID);
            request.addParameter("response_type", "code");
            request.addParameter("redirect_uri", REDIRECT_URI);
            request.addParameter("scope", "profile");
            request.addParameter("state", "authorize-policy-state");
            request.addParameter("code_challenge", "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM");
            request.addParameter("code_challenge_method", "S256");
            OauthContext previous = OauthContextHolder.bindDirect(
                    OauthContext.of(CLIENT_ID, OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                            .withTenantId(com.github.sparkzxl.iam.core.context.TenantId.of(TENANT_ID)));
            try {
                return controller.authorize(request);
            } finally {
                OauthContextHolder.restore(previous);
            }
        }
    }
}
