package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.CredentialGenerationValidator;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.token.AccessToken;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.AuthorizationTokenType;
import com.github.sparkzxl.iam.server.token.storage.AuthorizationStorageProjection;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.bootstrap.config.SdkApiBoundaryProperties;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * SDK 面 Bearer 边界拦截器单元测试。
 *
 * <p>覆盖：启动配置校验、认证负向矩阵、resource/scope 判定（含观察模式）、
 * 读/写动作分类 fail-closed、身份租户绑定与 {@code tenantId} 头忽略、审计发布。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class IamSdkBearerInterceptorTest {

    private static final String SDK_RESOURCE = "https://oauth.example.test/internal/api/v1";
    private static final String CONSOLE_RESOURCE = "https://oauth.example.test/admin";
    private static final String TOKEN = "sdk-token";

    private final AuthorizationService authorizationService = mock(AuthorizationService.class);
    private final IamAuditEventPublisher auditEventPublisher = mock(IamAuditEventPublisher.class);
    private final OauthContextManager oauthContextManager = new OauthContextManager(new ApolloOauthContextBinder());

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void startupFailsWhenEnforcedResourceIsBlank() {
        SdkApiBoundaryProperties properties = properties();
        properties.setResource("");
        IamSdkBearerInterceptor interceptor = new IamSdkBearerInterceptor(
                authorizationService, oauthContextManager, properties);

        assertThrows(IllegalStateException.class, interceptor::afterPropertiesSet);
    }

    @Test
    void observationModeAcceptsBlankResource() {
        SdkApiBoundaryProperties properties = properties();
        properties.setResource("");
        properties.setEnforceResource(false);
        IamSdkBearerInterceptor interceptor = new IamSdkBearerInterceptor(
                authorizationService, oauthContextManager, properties);

        interceptor.afterPropertiesSet();
    }

    @Test
    void missingBearerIsRejectedWithoutTokenLookup() throws Exception {
        IamSdkBearerInterceptor interceptor = interceptor(properties(), null);

        MockHttpServletResponse response = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(request("GET", "/internal/api/v1/users/7"), response, new Object()));

        assertEquals(HttpServletResponse.SC_FORBIDDEN, response.getStatus());
        verifyNoInteractions(authorizationService);
    }

    @Test
    void clientCredentialsTokenIsRejected() throws Exception {
        Authorization authorization = authorization(OAuth2Grant.CLIENT_CREDENTIALS,
                scopes("iam.admin.read"), SDK_RESOURCE);
        stubToken(authorization);
        IamSdkBearerInterceptor interceptor = interceptor(properties(), null);

        assertFalse(interceptor.preHandle(bearerRequest("GET", "/internal/api/v1/users/7"),
                new MockHttpServletResponse(), new Object()));
    }

    @Test
    void inactiveTokenIsRejected() throws Exception {
        Authorization authorization = authorization(OAuth2Grant.AUTHORIZATION_CODE,
                scopes("iam.admin.read"), SDK_RESOURCE);
        authorization = new Authorization(authorization.id(), authorization.tokenFamilyId(),
                authorization.registeredClientId(), authorization.principalName(), authorization.identity(),
                authorization.grantType(), authorization.authorizedScopes(),
                new AccessToken(TOKEN, Instant.now().minusSeconds(120), Instant.now().minusSeconds(60), false),
                null, Instant.now(), authorization.attributes(), null, 0L, null, null);
        stubToken(authorization);
        IamSdkBearerInterceptor interceptor = interceptor(properties(), null);

        assertFalse(interceptor.preHandle(bearerRequest("GET", "/internal/api/v1/users/7"),
                new MockHttpServletResponse(), new Object()));
    }

    @Test
    void staleCredentialGenerationIsRejected() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, scopes("iam.admin.read"), SDK_RESOURCE));
        CredentialGenerationValidator validator = mock(CredentialGenerationValidator.class);
        when(validator.isCurrent(any())).thenReturn(false);
        IamSdkBearerInterceptor interceptor = interceptor(properties(), validator);

        assertFalse(interceptor.preHandle(bearerRequest("GET", "/internal/api/v1/users/7"),
                new MockHttpServletResponse(), new Object()));
    }

    @Test
    void consoleResourceIsRejectedAndAudited() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, scopes("iam.admin.read"), CONSOLE_RESOURCE));
        IamSdkBearerInterceptor interceptor = interceptor(properties(), null);

        MockHttpServletResponse response = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(bearerRequest("GET", "/internal/api/v1/users/7"),
                response, new Object()));
        assertEquals(HttpServletResponse.SC_FORBIDDEN, response.getStatus());

        org.mockito.ArgumentCaptor<IamAuditEvent> captor =
                org.mockito.ArgumentCaptor.forClass(IamAuditEvent.class);
        verify(auditEventPublisher).publish(captor.capture());
        IamAuditEvent event = captor.getValue();
        assertEquals(IamAuditEventType.of("SDK_BOUNDARY_REJECTED"), event.type());
        assertEquals(IamAuditEventResult.DENIED, event.result());
        assertEquals("sdk-client", event.clientId());
        assertEquals("sdk.boundary", event.attributes().get(IamAuditAttribute.POLICY_ID));
        assertEquals("RESOURCE_MISMATCH", event.attributes().get(IamAuditAttribute.REASON_CODE));
    }

    @Test
    void observationModeAllowsResourceMismatch() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, scopes("iam.admin.read"), CONSOLE_RESOURCE));
        SdkApiBoundaryProperties properties = properties();
        properties.setEnforceResource(false);
        IamSdkBearerInterceptor interceptor = interceptor(properties, null);
        MockHttpServletRequest request = bearerRequest("GET", "/internal/api/v1/users/7");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(request, response, new Object()));
        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());
        interceptor.afterCompletion(request, response, new Object(), null);
    }

    @Test
    void identityTenantIsBoundAndTenantHeaderIgnored() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, scopes("iam.admin.read"), SDK_RESOURCE));
        IamSdkBearerInterceptor interceptor = interceptor(properties(), null);

        MockHttpServletRequest request = bearerRequest("GET", "/internal/api/v1/users/7");
        request.addHeader("tenantId", "victim-tenant");
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(request, response, new Object()));

        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());
        assertEquals("42", RequestLocalContextHolder.getUserId(String.class));
        interceptor.afterCompletion(request, response, new Object(), null);
    }

    @Test
    void readActionsUseReadScopeAndUnknownActionsFailClosedToWrite() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, scopes("iam.admin.read"), SDK_RESOURCE));
        IamSdkBearerInterceptor interceptor = interceptor(properties(), null);

        assertTrue(allows(interceptor, "POST", "/internal/api/v1/users:page"));
        assertTrue(allows(interceptor, "GET", "/internal/api/v1/users/7"));
        assertTrue(allows(interceptor, "POST", "/internal/api/v1/organizations/5:parent-ids"));
        assertTrue(allows(interceptor, "POST", "/internal/api/v1/menus:routers"));
        // 未登记的冒号动作与纯写路径一律要求 write scope（fail-closed）
        assertFalse(allows(interceptor, "POST", "/internal/api/v1/users"));
        assertFalse(allows(interceptor, "DELETE", "/internal/api/v1/users/9"));
        assertFalse(allows(interceptor, "POST", "/internal/api/v1/users:forgot-password"));
        assertFalse(allows(interceptor, "POST", "/internal/api/v1/role-authorities:batch-save"));
        assertFalse(allows(interceptor, "POST", "/internal/api/v1/users:undeclared-query"));
    }

    @Test
    void writeActionsUseWriteScope() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE, scopes("iam.admin.write"), SDK_RESOURCE));
        IamSdkBearerInterceptor interceptor = interceptor(properties(), null);

        assertTrue(allows(interceptor, "POST", "/internal/api/v1/users"));
        assertTrue(allows(interceptor, "DELETE", "/internal/api/v1/users/9"));
        // 只有 write scope 时读路径拒绝；本面不检查 userType（identity 的 userType=system 仍放行）
        assertFalse(allows(interceptor, "POST", "/internal/api/v1/users:page"));
    }

    private boolean allows(IamSdkBearerInterceptor interceptor, String method, String path) throws Exception {
        MockHttpServletRequest request = bearerRequest(method, path);
        MockHttpServletResponse response = new MockHttpServletResponse();
        boolean allowed = interceptor.preHandle(request, response, new Object());
        interceptor.afterCompletion(request, response, new Object(), null);
        return allowed;
    }

    private IamSdkBearerInterceptor interceptor(SdkApiBoundaryProperties properties,
                                                CredentialGenerationValidator validator) {
        IamSdkBearerInterceptor interceptor = new IamSdkBearerInterceptor(
                authorizationService, oauthContextManager, properties);
        interceptor.setAuditEventPublisher(auditEventPublisher);
        if (validator != null) {
            interceptor.setCredentialGenerationValidator(validator);
        }
        return interceptor;
    }

    private SdkApiBoundaryProperties properties() {
        SdkApiBoundaryProperties properties = new SdkApiBoundaryProperties();
        properties.setResource(SDK_RESOURCE);
        return properties;
    }

    private MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setContextPath("");
        return request;
    }

    private MockHttpServletRequest bearerRequest(String method, String path) {
        MockHttpServletRequest request = request(method, path);
        request.addHeader("Authorization", "Bearer " + TOKEN);
        return request;
    }

    private void stubToken(Authorization authorization) {
        when(authorizationService.findByToken(TOKEN, AuthorizationTokenType.ACCESS_TOKEN))
                .thenReturn(Optional.of(authorization));
    }

    private Set<String> scopes(String... values) {
        return new HashSet<>(java.util.Arrays.asList(values));
    }

    private Authorization authorization(OAuth2Grant grantType, Set<String> scopes, String resource) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userType", "system");
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("42", "alice", "Alice", "alice@example.test", "tenant-a",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
        Map<String, Object> attributes = new HashMap<>();
        if (resource != null) {
            attributes.put(AuthorizationStorageProjection.AUTHORIZED_RESOURCE, resource);
        }
        return new Authorization("auth-id", "family-id", "sdk-client", "42", identity,
                grantType, scopes,
                new AccessToken(TOKEN, Instant.now().minusSeconds(30), Instant.now().plusSeconds(60), false),
                null, Instant.now(), attributes, null, 0L, null, null);
    }
}
