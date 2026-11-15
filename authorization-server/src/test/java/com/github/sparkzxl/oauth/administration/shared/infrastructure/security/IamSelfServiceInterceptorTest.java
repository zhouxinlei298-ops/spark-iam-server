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
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 自服务面 Bearer 边界拦截器单元测试。
 *
 * <p>覆盖：认证负向矩阵（无凭证/未激活/client_credentials/世代过期）、
 * 身份租户绑定与 {@code tenantId} 头忽略、不检查 userType、审计发布。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class IamSelfServiceInterceptorTest {

    private static final String TOKEN = "self-token";

    private final AuthorizationService authorizationService = mock(AuthorizationService.class);
    private final IamAuditEventPublisher auditEventPublisher = mock(IamAuditEventPublisher.class);
    private final OauthContextManager oauthContextManager = new OauthContextManager(new ApolloOauthContextBinder());

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void missingBearerIsRejectedWithoutTokenLookup() throws Exception {
        IamSelfServiceInterceptor interceptor = interceptor(null);

        MockHttpServletResponse response = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(request("GET", "/me/info"), response, new Object()));

        assertEquals(HttpServletResponse.SC_FORBIDDEN, response.getStatus());
        verifyNoInteractions(authorizationService);
    }

    @Test
    void clientCredentialsTokenIsRejected() throws Exception {
        stubToken(authorization(OAuth2Grant.CLIENT_CREDENTIALS));
        IamSelfServiceInterceptor interceptor = interceptor(null);

        assertFalse(interceptor.preHandle(bearerRequest("GET", "/me/info"),
                new MockHttpServletResponse(), new Object()));
    }

    @Test
    void inactiveTokenIsRejected() throws Exception {
        Authorization authorization = authorization(OAuth2Grant.AUTHORIZATION_CODE);
        authorization = new Authorization(authorization.id(), authorization.tokenFamilyId(),
                authorization.registeredClientId(), authorization.principalName(), authorization.identity(),
                authorization.grantType(), authorization.authorizedScopes(),
                new AccessToken(TOKEN, Instant.now().minusSeconds(120), Instant.now().minusSeconds(60), false),
                null, Instant.now(), authorization.attributes(), null, 0L, null, null);
        stubToken(authorization);
        IamSelfServiceInterceptor interceptor = interceptor(null);

        assertFalse(interceptor.preHandle(bearerRequest("GET", "/me/info"),
                new MockHttpServletResponse(), new Object()));
    }

    @Test
    void staleCredentialGenerationIsRejected() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE));
        CredentialGenerationValidator validator = mock(CredentialGenerationValidator.class);
        when(validator.isCurrent(any())).thenReturn(false);
        IamSelfServiceInterceptor interceptor = interceptor(validator);

        assertFalse(interceptor.preHandle(bearerRequest("GET", "/me/info"),
                new MockHttpServletResponse(), new Object()));
    }

    @Test
    void identityTenantIsBoundAndTenantHeaderIgnored() throws Exception {
        stubToken(authorization(OAuth2Grant.AUTHORIZATION_CODE));
        IamSelfServiceInterceptor interceptor = interceptor(null);

        MockHttpServletRequest request = bearerRequest("GET", "/me/info");
        request.addHeader("tenantId", "victim-tenant");
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(request, response, new Object()));

        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());
        assertEquals("42", RequestLocalContextHolder.getUserId(String.class));
        interceptor.afterCompletion(request, response, new Object(), null);
    }

    @Test
    void rejectionIsAuditedWithStableReason() throws Exception {
        stubToken(authorization(OAuth2Grant.CLIENT_CREDENTIALS));
        IamSelfServiceInterceptor interceptor = interceptor(null);

        interceptor.preHandle(bearerRequest("GET", "/me/password"), new MockHttpServletResponse(), new Object());

        org.mockito.ArgumentCaptor<IamAuditEvent> captor =
                org.mockito.ArgumentCaptor.forClass(IamAuditEvent.class);
        verify(auditEventPublisher).publish(captor.capture());
        IamAuditEvent event = captor.getValue();
        assertEquals(IamAuditEventType.of("SELF_SERVICE_BOUNDARY_REJECTED"), event.type());
        assertEquals(IamAuditEventResult.DENIED, event.result());
        assertEquals("self-client", event.clientId());
        assertEquals("self-service.boundary", event.attributes().get(IamAuditAttribute.POLICY_ID));
        assertEquals("CLIENT_CREDENTIALS_TOKEN", event.attributes().get(IamAuditAttribute.REASON_CODE));
    }

    private IamSelfServiceInterceptor interceptor(CredentialGenerationValidator validator) {
        IamSelfServiceInterceptor interceptor = new IamSelfServiceInterceptor(
                authorizationService, oauthContextManager);
        interceptor.setAuditEventPublisher(auditEventPublisher);
        if (validator != null) {
            interceptor.setCredentialGenerationValidator(validator);
        }
        return interceptor;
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

    private Authorization authorization(OAuth2Grant grantType) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userType", "system");
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("42", "alice", "Alice", "alice@example.test", "tenant-a",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
        return new Authorization("auth-id", "family-id", "self-client", "42", identity,
                grantType, Collections.emptySet(),
                new AccessToken(TOKEN, Instant.now().minusSeconds(30), Instant.now().plusSeconds(60), false),
                null, Instant.now(), Collections.emptyMap(), null, 0L, null, null);
    }
}
