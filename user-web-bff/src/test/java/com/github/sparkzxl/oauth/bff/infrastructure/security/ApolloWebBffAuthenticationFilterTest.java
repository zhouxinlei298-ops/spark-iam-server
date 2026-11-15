package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.bff.BffCsrfTokenService;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;

import java.time.Instant;
import java.util.Collections;
import java.util.Optional;
import javax.servlet.FilterChain;
import javax.servlet.http.Cookie;

import com.github.sparkzxl.oauth.bff.application.service.BffSessionRefreshResult;
import com.github.sparkzxl.oauth.bff.application.service.BffTokenApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ApolloWebBFF认证过滤器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@ExtendWith(MockitoExtension.class)
class ApolloWebBffAuthenticationFilterTest {

    private static final String COOKIE_NAME = "__Host-apollo-bff";
    private static final String SESSION_ID = "bff-id";

    @Mock
    private BffSessionStore sessionStore;
    @Mock
    private FilterChain chain;
    @Mock
    private BffTokenApplicationService tokenApplicationService;

    private ApolloWebBffAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        BffSessionCookieService cookieService = new BffSessionCookieService(properties(), null, null);
        filter = new ApolloWebBffAuthenticationFilter(sessionStore, cookieService, null,
                tokenApplicationService, new BffCsrfTokenService());
    }

    @Test
    void setsSessionAndIdentityAttributesForValidBffSession() throws Exception {
        MockHttpServletRequest request = apiRequest("GET", "/bff/admin/users");
        request.setCookies(bffCookie(SESSION_ID));
        MockHttpServletResponse response = new MockHttpServletResponse();
        BffSession session = session("sub-1", "csrf-token");
        when(sessionStore.findSession(SESSION_ID)).thenReturn(Optional.of(session));
        when(tokenApplicationService.refreshIfNecessary(session))
                .thenReturn(BffSessionRefreshResult.resolved(session));

        filter.doFilter(request, response, chain);

        assertEquals(session, request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE));
        assertNotNull(request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE));
        verify(chain).doFilter(request, response);
    }

    @Test
    void refreshesAccessTokenBeforeForwardingAdminRequest() throws Exception {
        MockHttpServletRequest request = apiRequest("GET", "/bff/admin/users");
        request.setCookies(bffCookie(SESSION_ID));
        MockHttpServletResponse response = new MockHttpServletResponse();
        BffSession expired = new BffSession(SESSION_ID, identity("sub-1"), "spark-user-web", "csrf-token", "old-access",
                "refresh", "Bearer", Instant.now().minusSeconds(1), Collections.emptySet(),
                Instant.now().plusSeconds(60), null);
        BffSession refreshed = new BffSession(SESSION_ID, identity("sub-1"), "spark-user-web", "csrf-token", "new-access",
                "new-refresh", "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), null);
        when(sessionStore.findSession(SESSION_ID)).thenReturn(Optional.of(expired));
        when(tokenApplicationService.refreshIfNecessary(expired)).thenReturn(BffSessionRefreshResult.resolved(refreshed));
        filter = new ApolloWebBffAuthenticationFilter(sessionStore,
                new BffSessionCookieService(properties(), null, null), null,
                tokenApplicationService, new BffCsrfTokenService());

        filter.doFilter(request, response, chain);

        verify(tokenApplicationService).refreshIfNecessary(expired);
        assertEquals(refreshed, request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE));
        verify(chain).doFilter(request, response);
    }

    @Test
    void clearsCookieAndRejectsAdminRequestWhenTokenRefreshInvalidatesSession() throws Exception {
        MockHttpServletRequest request = apiRequest("GET", "/bff/admin/users");
        request.setCookies(bffCookie(SESSION_ID));
        MockHttpServletResponse response = new MockHttpServletResponse();
        BffSession expired = new BffSession(SESSION_ID, identity("sub-1"), "spark-user-web", "csrf-token", "old-access",
                "refresh", "Bearer", Instant.now().minusSeconds(1), Collections.emptySet(),
                Instant.now().plusSeconds(60), null);
        when(sessionStore.findSession(SESSION_ID)).thenReturn(Optional.of(expired));
        when(tokenApplicationService.refreshIfNecessary(expired)).thenReturn(BffSessionRefreshResult.invalidated());
        filter = new ApolloWebBffAuthenticationFilter(sessionStore,
                new BffSessionCookieService(properties(), null, null), null,
                tokenApplicationService, new BffCsrfTokenService());

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertNotNull(response.getHeader("Set-Cookie"));
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void rejectsApiCallWithoutBffSessionWithUnauthorized() throws Exception {
        MockHttpServletRequest request = apiRequest("GET", "/bff/admin/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"error\":\"invalid_token\""));
        assertTrue(response.getContentAsString().contains("\"error_description\":\"session_unauthorized\""));
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void rejectsNonSafeApiCallWithMissingCsrfToken() throws Exception {
        MockHttpServletRequest request = apiRequest("POST", "/bff/admin/users");
        request.setCookies(bffCookie(SESSION_ID));
        MockHttpServletResponse response = new MockHttpServletResponse();
        BffSession session = session("sub-1", "csrf-token");
        when(sessionStore.findSession(SESSION_ID)).thenReturn(Optional.of(session));
        when(tokenApplicationService.refreshIfNecessary(session))
                .thenReturn(BffSessionRefreshResult.resolved(session));

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("\"error\":\"access_denied\""));
        assertTrue(response.getContentAsString().contains("\"error_description\":\"csrf_forbidden\""));
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void allowsNonSafeApiCallWithMatchingCsrfToken() throws Exception {
        MockHttpServletRequest request = apiRequest("POST", "/bff/admin/users");
        request.addHeader("X-CSRF-Token", "csrf-token");
        request.setCookies(bffCookie(SESSION_ID));
        MockHttpServletResponse response = new MockHttpServletResponse();
        BffSession session = session("sub-1", "csrf-token");
        when(sessionStore.findSession(SESSION_ID)).thenReturn(Optional.of(session));
        when(tokenApplicationService.refreshIfNecessary(session))
                .thenReturn(BffSessionRefreshResult.resolved(session));

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    void tenantContextRequiresAnAuthenticatedCsrfProtectedBffSession() throws Exception {
        MockHttpServletRequest request = apiRequest("POST", "/bff/change-tenant");
        request.setCookies(bffCookie(SESSION_ID));
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(sessionStore.findSession(SESSION_ID)).thenReturn(Optional.of(session("sub-1", "csrf-token")));

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void sessionEndpointWithoutSessionFallsThroughToController() throws Exception {
        MockHttpServletRequest request = apiRequest("GET", "/bff/session");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertNull(request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE));
        verify(chain).doFilter(request, response);
    }

    @Test
    void oidcLogoutWithSessionRequiresCsrfToken() throws Exception {
        MockHttpServletRequest request = apiRequest("POST", "/bff/logout-oidc");
        request.setCookies(bffCookie(SESSION_ID));
        MockHttpServletResponse response = new MockHttpServletResponse();
        BffSession session = session("sub-1", "csrf-token");
        when(sessionStore.findSession(SESSION_ID)).thenReturn(Optional.of(session));

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void securitySessionsEndpointRequiresAuthenticatedSession() throws Exception {
        MockHttpServletRequest request = apiRequest("GET", "/bff/security/sessions");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void securitySessionRevocationWithoutCsrfTokenIsForbidden() throws Exception {
        MockHttpServletRequest request = apiRequest("DELETE", "/bff/security/sessions/handle-9");
        request.setCookies(bffCookie(SESSION_ID));
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(sessionStore.findSession(SESSION_ID)).thenReturn(Optional.of(session("sub-1", "csrf-token")));

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void securitySessionRevocationWithMatchingCsrfTokenProceeds() throws Exception {
        MockHttpServletRequest request = apiRequest("DELETE", "/bff/security/sessions/handle-9");
        request.setCookies(bffCookie(SESSION_ID));
        request.addHeader("X-CSRF-Token", "csrf-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        when(sessionStore.findSession(SESSION_ID)).thenReturn(Optional.of(session("sub-1", "csrf-token")));

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    private MockHttpServletRequest apiRequest(String method, String uri) {
        return new MockHttpServletRequest(method, uri);
    }

    private BffSession session(String subject, String csrfToken) {
        return new BffSession(SESSION_ID, identity(subject), "spark-user-web", csrfToken, "access", "refresh",
                "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), null);
    }

    private AuthenticatedIdentity identity(String subject) {
        return new AuthenticatedIdentity(
                new IdentityPrincipal(subject, "alice", "Alice", "alice@example.com", "tenant-1",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }

    private BffProperties properties() {
        BffProperties properties = new BffProperties();
        properties.setCookieName(COOKIE_NAME);
        return properties;
    }

    private Cookie bffCookie(String value) {
        return new Cookie(COOKIE_NAME, value);
    }

}
