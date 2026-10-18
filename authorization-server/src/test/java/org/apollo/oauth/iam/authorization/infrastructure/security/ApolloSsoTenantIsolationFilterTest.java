package org.apollo.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.spring.web.sso.SsoSessionAuthenticationFilter;
import com.github.sparkzxl.iam.spring.web.sso.SsoSessionCookieService;
import com.github.sparkzxl.iam.spring.web.sso.SsoSessionCookieSettings;
import com.github.sparkzxl.iam.sso.SsoSessionService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.servlet.FilterChain;
import javax.servlet.http.Cookie;
import org.apollo.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import org.apollo.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ApolloSSO租户Isolation过滤器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class ApolloSsoTenantIsolationFilterTest {

    @Mock
    private FilterChain chain;

    private ObjectProvider<SsoSessionCookieService> cookieProvider;
    private ObjectProvider<SsoSessionService> sessionServiceProvider;
    private SsoSessionService sessionService;
    private ObjectProvider<com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener> listenerProvider;
    private ApolloSsoTenantIsolationFilter filter;

    @BeforeEach
    void setUp() {
        SsoSessionCookieService cookieService = new SsoSessionCookieService(
                new SsoSessionCookieSettings("SPARK_IAM_SSO_TEST", false, "Lax"));
        cookieProvider = mock(ObjectProvider.class);
        // 宽松校验：只有跨租户路径才会清理 Cookie。
        lenient().when(cookieProvider.getIfAvailable()).thenReturn(cookieService);
        sessionService = mock(SsoSessionService.class);
        sessionServiceProvider = mock(ObjectProvider.class);
        lenient().when(sessionServiceProvider.getIfAvailable()).thenReturn(sessionService);
        @SuppressWarnings("unchecked")
        ObjectProvider<com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener> provider =
                mock(ObjectProvider.class);
        this.listenerProvider = provider;
        lenient().when(listenerProvider.getIfAvailable()).thenReturn(null);
        filter = new ApolloSsoTenantIsolationFilter(cookieProvider, sessionServiceProvider, listenerProvider,
                disabledPolicyService(), "/oauth2/authorize");
    }

    @Test
    void matchingTenantLeavesIdentityIntact() throws Exception {
        MockHttpServletRequest request = authorizeRequest(identity("tenant-a"));

        runWithContext("tenant-a", () -> filter.doFilter(request, new MockHttpServletResponse(), chain));

        assertNotNull(request.getAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE));
        verify(chain).doFilter(any(), any());
    }

    @Test
    void crossTenantIdentityIsRevokedAndCookieCleared() throws Exception {
        MockHttpServletRequest request = authorizeRequest(identity("tenant-a"));

        MockHttpServletResponse response = new MockHttpServletResponse();
        runWithContext("tenant-b", () -> filter.doFilter(request, response, chain));

        assertNull(request.getAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE));
        assertNull(request.getAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_SUBJECT_ATTRIBUTE));
        assertEquals(1, response.getHeaders("Set-Cookie").size());
        String cookieHeader = response.getHeader("Set-Cookie");
        String value = cookieHeader.substring(cookieHeader.indexOf('=') + 1, cookieHeader.indexOf(';'));
        assertEquals("", value);
        verify(sessionService).revoke(anyString());
        verify(chain).doFilter(any(), any());
    }

    @Test
    void crossTenantRevocationPublishesReliableAuditEvent() throws Exception {
        ArrayList<IamAuditEvent> events = new ArrayList<>();
        ApolloSsoTenantIsolationFilter auditedFilter = new ApolloSsoTenantIsolationFilter(
                cookieProvider, sessionServiceProvider, listenerProvider,
                disabledPolicyService(), "/oauth2/authorize",
                new SecurityAuditReferenceHasher(org.apollo.oauth.keyringtest.KeyringTestSupport.audit(Base64.getEncoder().encodeToString(new byte[32]))),
                events::add);
        MockHttpServletRequest request = authorizeRequest(identity("tenant-a"));
        OauthContext context = OauthContext.of("client-a", OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                .withAttribute(ApolloOauthContextBinder.TENANT_ID_KEY, "tenant-b");
        OauthContext previous = OauthContextHolder.bindDirect(context);

        try {
            auditedFilter.doFilter(request, new MockHttpServletResponse(), chain);
        } finally {
            OauthContextHolder.restore(previous);
        }

        assertEquals(1, events.size());
        assertEquals(IamAuditEventType.CROSS_TENANT_SESSION_REJECTED, events.get(0).type());
        assertEquals("tenant-b", events.get(0).tenantId().value());
        assertEquals("client-a", events.get(0).clientId());
        assertNotNull(events.get(0).actorRef());
        assertNotEquals("user-1", events.get(0).actorRef());
        verify(sessionService).revoke(anyString());
    }

    @Test
    void activeSsoPolicyDenialRevokesEvenWhenLegacyTenantsMatch() throws Exception {
        org.apollo.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties properties =
                new org.apollo.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties();
        properties.setEnabled(true);
        properties.setAllowedClients(Collections.singleton("client-a"));
        org.apollo.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService policyService =
                new org.apollo.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService(properties,
                        request -> com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision.deny(
                                "test-sso-policy", "cross_tenant_denied", "denied"));
        ApolloSsoTenantIsolationFilter policyFilter = new ApolloSsoTenantIsolationFilter(
                cookieProvider, sessionServiceProvider, listenerProvider, policyService, "/oauth2/authorize");
        MockHttpServletRequest request = authorizeRequest(identity("tenant-a"));
        OauthContext context = OauthContext.of("client-a", OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                .withAttribute(ApolloOauthContextBinder.TENANT_ID_KEY, "tenant-a")
                .withTenantId(com.github.sparkzxl.iam.core.context.TenantId.of("tenant-a"));
        OauthContext previous = OauthContextHolder.bindDirect(context);

        try {
            policyFilter.doFilter(request, new MockHttpServletResponse(), chain);
        } finally {
            OauthContextHolder.restore(previous);
        }

        assertNull(request.getAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE));
        verify(chain).doFilter(any(), any());
    }

    @Test
    void serverSideRevocationFailureStopsAuthorizeBeforeTheChain() throws Exception {
        doThrow(new IllegalStateException("session store unavailable"))
                .when(sessionService).revoke(anyString());
        MockHttpServletRequest request = authorizeRequest(identity("tenant-a"));

        assertThrows(IllegalStateException.class,
                () -> runWithContext("tenant-b", () -> filter.doFilter(request, new MockHttpServletResponse(), chain)));

        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void reliableAuditFailureStopsAuthorizeAfterServerSideRevocation() throws Exception {
        ApolloSsoTenantIsolationFilter auditedFilter = new ApolloSsoTenantIsolationFilter(
                cookieProvider, sessionServiceProvider, listenerProvider, disabledPolicyService(),
                "/oauth2/authorize", event -> {
            throw new IllegalStateException("audit outbox unavailable");
        });
        MockHttpServletRequest request = authorizeRequest(identity("tenant-a"));

        assertThrows(IllegalStateException.class,
                () -> runWithContext("tenant-b", () -> auditedFilter.doFilter(
                        request, new MockHttpServletResponse(), chain)));

        verify(sessionService).revoke(anyString());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void blankSessionTenantDefaultsToMasterAndStillChecked() throws Exception {
        MockHttpServletRequest request = authorizeRequest(identity(null));

        runWithContext("tenant-a", () -> filter.doFilter(request, new MockHttpServletResponse(), chain));

        assertNull(request.getAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE));
    }

    @Test
    void blankSessionTenantMatchingMasterIsLeftIntact() throws Exception {
        MockHttpServletRequest request = authorizeRequest(identity(null));

        runWithContext("master", () -> filter.doFilter(request, new MockHttpServletResponse(), chain));

        assertNotNull(request.getAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE));
    }

    @Test
    void missingClientTenantLeavesIdentityAlone() throws Exception {
        MockHttpServletRequest request = authorizeRequest(identity("tenant-a"));

        // 上下文中没有客户端租户——模拟未知客户端。
        runWithContext(null, () -> filter.doFilter(request, new MockHttpServletResponse(), chain));

        assertNotNull(request.getAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE));
    }

    @Test
    void nonAuthorizeRequestIsSkipped() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth/token");
        request.setAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE, identity("tenant-a"));

        runWithContext("tenant-b", () -> filter.doFilter(request, new MockHttpServletResponse(), chain));

        assertNotNull(request.getAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE));
    }

    @Test
    void filterOrderRunsImmediatelyAfterSsoFilter() {
        assertEquals(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 22, filter.order());
    }

    private void runWithContext(String clientTenant, ServletExceptionRunnable operation)
            throws Exception {
        OauthContext context = clientTenant != null
                ? OauthContext.of(OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                  .withAttribute(ApolloOauthContextBinder.TENANT_ID_KEY, clientTenant)
                  .withTenantId(com.github.sparkzxl.iam.core.context.TenantId.of(clientTenant))
                : null;
        OauthContext previous = context != null ? OauthContextHolder.bindDirect(context) : null;
        try {
            operation.run();
        } finally {
            if (context != null) {
                OauthContextHolder.restore(previous);
            }
        }
    }

    /**
     * Servlet异常Runnable。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @FunctionalInterface
    private interface ServletExceptionRunnable {
        /**
         * 执行。
         *
         */
        void run() throws Exception;
    }

    private MockHttpServletRequest authorizeRequest(AuthenticatedIdentity identity) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorize");
        request.setCookies(new Cookie("SPARK_IAM_SSO_TEST", UUID.randomUUID().toString()));
        if (identity != null) {
            request.setAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE, identity);
            request.setAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_SUBJECT_ATTRIBUTE,
                    identity.principal().subject());
        }
        return request;
    }

    private static AuthenticatedIdentity identity(String tenantId) {
        return new AuthenticatedIdentity(
                new IdentityPrincipal("user-1", "alice", "Alice", null, tenantId,
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.parse("2026-07-26T00:00:00Z"),
                Collections.emptyMap());
    }

    private org.apollo.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService disabledPolicyService() {
        return new org.apollo.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService(
                new org.apollo.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties(),
                request -> com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision.allow());
    }
}
