package org.apollo.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextBinder;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.context.OauthContextScope;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.token.AccessToken;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.AuthorizationTokenType;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.apollo.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.apollo.oauth.sharedkernel.security.TenantContextSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * SparkIam管理Bearer拦截器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class IamAdminBearerInterceptorTest {

    private static final String TENANT_CONTEXT_SECRET = "test-tenant-context-secret";

    @Mock
    private AuthorizationService authorizationService;

    @AfterEach
    void clearContext() {
        RequestLocalContextHolder.remove();
        OauthContextHolder.clear();
    }

    @Test
    void permitsVerifiedHumanTokenAndBindsTheFrozenIdentity() throws Exception {
        MockHttpServletRequest request = request();
        MockHttpServletResponse response = new MockHttpServletResponse();
        trustedAuthorization("authorization_code");

        assertTrue(interceptor().preHandle(request, response, new Object()));

        assertEquals("42", RequestLocalContextHolder.getUserId(String.class));
        assertEquals("alice", RequestLocalContextHolder.getAccount());
        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());
    }

    @Test
    void rejectsClientCredentialsGrant() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(authorizationService.findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("client_credentials", "master",
                        identity("batch-service", "tenant-a"))));

        assertFalse(interceptor().preHandle(request(), response, new Object()));

        assertEquals(403, response.getStatus());
    }

    @Test
    void permitsNonClientCredentialsGrant() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        trustedAuthorization("extension_password");

        assertTrue(interceptor().preHandle(request(), response, new Object()));

        assertEquals("42", RequestLocalContextHolder.getUserId(String.class));
    }

    @Test
    void rejectsMissingBearerToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/user/page");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertFalse(interceptor().preHandle(request, response, new Object()));

        assertEquals(403, response.getStatus());
        verify(authorizationService, never()).findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN);
    }

    @Test
    void rejectsWhenAuthorizationNotFound() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(authorizationService.findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.empty());

        assertFalse(interceptor().preHandle(request(), response, new Object()));

        assertEquals(403, response.getStatus());
    }

    @Test
    void usesTenantContextSignedByBff() throws Exception {
        MockHttpServletRequest request = request();
        String timestamp = String.valueOf(System.currentTimeMillis());
        request.addHeader(TenantContextSignature.SOURCE_HEADER,
                TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE);
        request.addHeader("tenantId", "tenant-b");
        request.addHeader(TenantContextSignature.TIMESTAMP_HEADER, timestamp);
        request.addHeader(TenantContextSignature.SIGNATURE_HEADER,
                org.apollo.oauth.keyringtest.KeyringTestSupport.bff(TENANT_CONTEXT_SECRET).sign(
                        TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE, "tenant-b", timestamp, "signed-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        trustedAuthorization("authorization_code");

        assertTrue(interceptor().preHandle(request, response, new Object()));

        assertEquals("tenant-b", RequestLocalContextHolder.getTenantId());
    }

    @Test
    void ignoresSelectedTenantContextForPersonalIdentityRequests() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/personal/info");
        request.addHeader("Authorization", "Bearer signed-token");
        request.addHeader(TenantContextSignature.SOURCE_HEADER,
                TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE);
        request.addHeader("tenantId", "tenant-b");
        String timestamp = String.valueOf(System.currentTimeMillis());
        request.addHeader(TenantContextSignature.TIMESTAMP_HEADER, timestamp);
        request.addHeader(TenantContextSignature.SIGNATURE_HEADER,
                org.apollo.oauth.keyringtest.KeyringTestSupport.bff(TENANT_CONTEXT_SECRET).sign(
                        TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE, "tenant-b", timestamp,
                        "signed-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        trustedAuthorization("authorization_code");

        assertTrue(interceptor().preHandle(request, response, new Object()));

        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin/personal/basic-info/update", "/admin/personal/contact/phone/code",
            "/admin/personal/contact/email", "/admin/personal/login-logs", "/admin/personal/authorizations/revoke-all",
            "/admin/personal/consents", "/admin/personal/social-bindings/1", "/admin/personal/sso-sessions/revoke-all",
            "/admin/personal/password/code", "/admin/personal/password", "/admin/personal/avatar/upload",
            "/admin/personal/passkeys", "/admin/personal/passkeys/registration/options",
            "/admin/personal/verification-credentials", "/admin/personal/verification-credentials/recovery-codes"})
    void selfServiceAlwaysUsesIdentityTenantWithAContextPath(String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/app" + path);
        request.setContextPath("/app");
        request.addHeader("Authorization", "Bearer signed-token");
        String timestamp = String.valueOf(System.currentTimeMillis());
        request.addHeader("tenantId", "tenant-b");
        request.addHeader(TenantContextSignature.SOURCE_HEADER, TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE);
        request.addHeader(TenantContextSignature.TIMESTAMP_HEADER, timestamp);
        request.addHeader(TenantContextSignature.SIGNATURE_HEADER, org.apollo.oauth.keyringtest.KeyringTestSupport.bff(TENANT_CONTEXT_SECRET).sign(
                TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE, "tenant-b", timestamp, "signed-token"));
        trustedAuthorization("authorization_code");
        IamAdminBearerInterceptor interceptor = interceptor();
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());
        assertEquals("42", RequestLocalContextHolder.getUserId(String.class));
        interceptor.afterCompletion(request, new MockHttpServletResponse(), new Object(), null);
        assertEquals("", RequestLocalContextHolder.getTenantId());
    }

    @Test
    void rejectsIdentityWithoutTenant() throws Exception {
        when(authorizationService.findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("authorization_code", "master", identity("42", null))));
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertFalse(interceptor().preHandle(request(), response, new Object()));
        assertEquals(403, response.getStatus());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin/personalized/page", "/admin/personal-settings/page", "/admin/user/page"})
    void managementPathsKeepSignedWorkTenant(String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.addHeader("Authorization", "Bearer signed-token");
        String timestamp = String.valueOf(System.currentTimeMillis());
        request.addHeader("tenantId", "tenant-b");
        request.addHeader(TenantContextSignature.SOURCE_HEADER, TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE);
        request.addHeader(TenantContextSignature.TIMESTAMP_HEADER, timestamp);
        request.addHeader(TenantContextSignature.SIGNATURE_HEADER, org.apollo.oauth.keyringtest.KeyringTestSupport.bff(TENANT_CONTEXT_SECRET).sign(
                TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE, "tenant-b", timestamp, "signed-token"));
        trustedAuthorization("authorization_code");
        assertTrue(interceptor().preHandle(request, new MockHttpServletResponse(), new Object()));
        assertEquals("tenant-b", RequestLocalContextHolder.getTenantId());
    }

    @Test
    void ignoresUnsignedTenantContextFromExternalBearerRequests() throws Exception {
        MockHttpServletRequest request = request();
        request.addHeader("tenantId", "tenant-b");
        MockHttpServletResponse response = new MockHttpServletResponse();
        trustedAuthorization("authorization_code");

        assertTrue(interceptor().preHandle(request, response, new Object()));

        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());
    }

    @Test
    void ignoresSignedTenantContextFromANonManagementBffSource() throws Exception {
        MockHttpServletRequest request = request();
        String timestamp = String.valueOf(System.currentTimeMillis());
        request.addHeader(TenantContextSignature.SOURCE_HEADER, "other-bff");
        request.addHeader("tenantId", "tenant-b");
        request.addHeader(TenantContextSignature.TIMESTAMP_HEADER, timestamp);
        request.addHeader(TenantContextSignature.SIGNATURE_HEADER,
                org.apollo.oauth.keyringtest.KeyringTestSupport.bff(TENANT_CONTEXT_SECRET).sign("other-bff", "tenant-b", timestamp,
                        "signed-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        trustedAuthorization("authorization_code");

        assertTrue(interceptor().preHandle(request, response, new Object()));

        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());
    }

    @Test
    void ignoresSignedTenantContextWhenTokenWasNotIssuedToTheManagementClient() throws Exception {
        MockHttpServletRequest request = request();
        String timestamp = String.valueOf(System.currentTimeMillis());
        request.addHeader(TenantContextSignature.SOURCE_HEADER,
                TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE);
        request.addHeader("tenantId", "tenant-b");
        request.addHeader(TenantContextSignature.TIMESTAMP_HEADER, timestamp);
        request.addHeader(TenantContextSignature.SIGNATURE_HEADER,
                org.apollo.oauth.keyringtest.KeyringTestSupport.bff(TENANT_CONTEXT_SECRET).sign(
                        TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE, "tenant-b", timestamp, "signed-token"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(authorizationService.findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("authorization_code", "other-client",
                        identity("42", "tenant-a"))));

        assertTrue(interceptor().preHandle(request, response, new Object()));

        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());
    }

    @Test
    void explicitHostConfigurationInjectsValidatorIntoTheManagementBoundary() {
        trustedAuthorization("authorization_code");
        new org.springframework.boot.test.context.runner.ApplicationContextRunner()
                .withUserConfiguration(org.apollo.oauth.bootstrap.config.PublicCredentialGenerationConfiguration.class)
                .withPropertyValues("public-account.credential-generation.enabled=true", "spark-iam.enabled=true")
                .withBean(com.github.sparkzxl.iam.core.user.CredentialGenerationLookup.class,
                        () -> (tenant, subject) -> 52L)
                .withBean(IamAdminBearerInterceptor.class, this::interceptor)
                .run(context -> {
                    MockHttpServletResponse response = new MockHttpServletResponse();
                    assertFalse(context.getBean(IamAdminBearerInterceptor.class).preHandle(request(), response, new Object()));
                    assertEquals(403, response.getStatus());
                    assertFalse(OauthContextHolder.current().isPresent());
                });
    }

    @Test
    void sameActiveAccessTokenIsRejectedAfterGenerationAdvances() throws Exception {
        java.util.concurrent.atomic.AtomicLong current = new java.util.concurrent.atomic.AtomicLong(51L);
        AuthenticatedIdentity original = identity("42", "tenant-a");
        AuthenticatedIdentity issued = new AuthenticatedIdentity(original.principal(), original.authorities(),
                original.authenticatedAt(), original.claims(), 51L);
        when(authorizationService.findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("authorization_code", "master", issued)));
        IamAdminBearerInterceptor guarded = interceptor();
        guarded.setCredentialGenerationValidator(new com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator(
                (tenant, subject) -> current.get()));
        MockHttpServletRequest accepted = request();
        MockHttpServletResponse acceptedResponse = new MockHttpServletResponse();
        assertTrue(guarded.preHandle(accepted, acceptedResponse, new Object()));
        guarded.afterCompletion(accepted, acceptedResponse, new Object(), null);
        current.incrementAndGet();
        MockHttpServletResponse rejected = new MockHttpServletResponse();
        assertFalse(guarded.preHandle(request(), rejected, new Object()));
        assertEquals(403, rejected.getStatus());
        assertFalse(OauthContextHolder.current().isPresent());
    }

    /** 通过 MVC handler 链路验证同一 active bearer 在权威世代递增后立即被 HTTP 403 拒绝。 */
    @Test
    void sameActiveBearerIsRejectedByMvcPipelineAfterGenerationAdvances() throws Exception {
        java.util.concurrent.atomic.AtomicLong current = new java.util.concurrent.atomic.AtomicLong(51L);
        java.util.concurrent.atomic.AtomicInteger controllerCalls = new java.util.concurrent.atomic.AtomicInteger();
        AuthenticatedIdentity original = identity("42", "tenant-a");
        AuthenticatedIdentity issued = new AuthenticatedIdentity(original.principal(), original.authorities(),
                original.authenticatedAt(), original.claims(), 51L);
        when(authorizationService.findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization("authorization_code", "master", issued)));
        IamAdminBearerInterceptor guarded = interceptor();
        guarded.setCredentialGenerationValidator(new com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator(
                (tenant, subject) -> current.get()));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminGenerationProbeController(controllerCalls))
                .addInterceptors(guarded)
                .build();

        mockMvc.perform(get("/admin/user/page").header("Authorization", "Bearer signed-token"))
                .andExpect(status().isOk());
        assertEquals(1, controllerCalls.get());

        current.incrementAndGet();
        mockMvc.perform(get("/admin/user/page").header("Authorization", "Bearer signed-token"))
                .andExpect(status().isForbidden());
        assertEquals(1, controllerCalls.get(), "旧世代请求必须在 controller 前拒绝");
        assertFalse(OauthContextHolder.current().isPresent());
    }

    /** 世代检查在上下文绑定前执行，旧快照和存储故障均不能继续进入管理接口。 */
    @Test
    void generationCheckRejectsLegacyAndStorageFailureBeforeBindingContext() throws Exception {
        trustedAuthorization("authorization_code");
        IamAdminBearerInterceptor guarded = interceptor();
        guarded.setCredentialGenerationValidator(new com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator(
                (tenant, subject) -> 52L));
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertFalse(guarded.preHandle(request(), response, new Object()));
        assertEquals(403, response.getStatus());
        assertFalse(OauthContextHolder.current().isPresent());
        guarded.setCredentialGenerationValidator(identity -> { throw new IllegalStateException("isolated store failure"); });
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> guarded.preHandle(request(), new MockHttpServletResponse(), new Object()));
        assertFalse(OauthContextHolder.current().isPresent());
    }

    private IamAdminBearerInterceptor interceptor() {
        return new IamAdminBearerInterceptor(authorizationService,
                new OauthContextManager(new ApolloOauthContextBinder()), org.apollo.oauth.keyringtest.KeyringTestSupport.bff(TENANT_CONTEXT_SECRET));
    }

    /**
     * 配平守卫：/admin/** 是本项目手工管理作用域的唯一入口（preHandle 绑定、afterCompletion 关闭）。
     *
     * <p>OauthContextHolder 是静态 ThreadLocal 而容器线程会复用，忘记关闭会导致下一个请求继承上一个
     * 请求的身份与租户。这里直接断言绑定与关闭一一对应，且收尾后 holder 与宿主租户上下文都已清空。</p>
     */
    @Test
    void closesTheBoundContextInAfterCompletion() throws Exception {
        BalancingOauthContextBinder binder = new BalancingOauthContextBinder(new ApolloOauthContextBinder());
        IamAdminBearerInterceptor interceptor = new IamAdminBearerInterceptor(authorizationService,
                new OauthContextManager(binder), org.apollo.oauth.keyringtest.KeyringTestSupport.bff(TENANT_CONTEXT_SECRET));
        MockHttpServletRequest request = request();
        MockHttpServletResponse response = new MockHttpServletResponse();
        trustedAuthorization("authorization_code");

        assertTrue(interceptor.preHandle(request, response, new Object()));

        assertEquals(1, binder.bindCount());
        assertEquals(1, binder.outstanding(), "preHandle 之后作用域应处于打开状态");
        assertTrue(OauthContextHolder.current().isPresent());

        interceptor.afterCompletion(request, response, new Object(), null);

        assertEquals(1, binder.closeCount());
        assertEquals(0, binder.outstanding(), "afterCompletion 必须关闭 preHandle 绑定的作用域");
        assertFalse(OauthContextHolder.current().isPresent());
        assertTrue(com.github.sparkzxl.iam.core.util.StringUtils.isBlank(RequestLocalContextHolder.getTenantId()));
    }

    /**
     * BalancingOAuth上下文Binder。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class BalancingOauthContextBinder implements OauthContextBinder {

        private final OauthContextBinder delegate;
        private final AtomicInteger bindCount = new AtomicInteger();
        private final AtomicInteger closeCount = new AtomicInteger();

        private BalancingOauthContextBinder(OauthContextBinder delegate) {
            this.delegate = delegate;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public OauthContextScope bind(OauthContext context) {
            OauthContextScope scope = delegate.bind(context);
            bindCount.incrementAndGet();
            return () -> {
                closeCount.incrementAndGet();
                scope.close();
            };
        }

        private int bindCount() {
            return bindCount.get();
        }

        private int closeCount() {
            return closeCount.get();
        }

        private int outstanding() {
            return bindCount.get() - closeCount.get();
        }
    }

    private void trustedAuthorization(String grantType) {
        when(authorizationService.findByToken("signed-token", AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization(grantType, "master", identity("42", "tenant-a"))));
    }

    private Authorization authorization(String grantType, String registeredClientId, AuthenticatedIdentity identity) {
        return new Authorization("auth-id", "family-id", registeredClientId, identity.principal().subject(),
                identity, OAuth2Grant.of(grantType), Collections.emptySet(),
                new AccessToken("signed-token", Instant.now().minusSeconds(60), Instant.now().plusSeconds(60), false),
                null, Instant.now(), Collections.emptyMap(), null, 0L, null);
    }

    private AuthenticatedIdentity identity(String subject, String tenantId) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("userType", "master");
        return new AuthenticatedIdentity(
                new IdentityPrincipal(subject, "alice", "Alice", "alice@example.com", tenantId,
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/user/page");
        request.addHeader("Authorization", "Bearer signed-token");
        return request;
    }

    /** 仅用于断言拦截器真正位于 MVC handler 前的测试端点。 */
    @RestController
    private static final class AdminGenerationProbeController {

        private final java.util.concurrent.atomic.AtomicInteger calls;

        private AdminGenerationProbeController(java.util.concurrent.atomic.AtomicInteger calls) {
            this.calls = calls;
        }

        @GetMapping("/admin/user/page")
        public String page() {
            calls.incrementAndGet();
            return "ok";
        }
    }
}
