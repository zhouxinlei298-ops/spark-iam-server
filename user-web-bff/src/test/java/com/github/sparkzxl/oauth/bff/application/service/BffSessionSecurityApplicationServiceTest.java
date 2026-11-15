package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.bff.BffCsrfTokenService;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.github.sparkzxl.oauth.bff.infrastructure.security.ApolloWebBffAuthenticationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionCookieService;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffTokenRevocation;
import com.github.sparkzxl.oauth.bff.infrastructure.security.InMemoryBffSessionStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BFF会话安全应用服务测试。
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@ExtendWith(MockitoExtension.class)
class BffSessionSecurityApplicationServiceTest {

    private static final String SUBJECT = "sub-1";
    private static final String CURRENT_SESSION_ID = "session-current";
    private static final String CURRENT_HANDLE = "handle-current";

    @Mock
    private BffTokenRevocation tokenRevocation;
    @Mock
    private OidcClientRegistrationRepository registrationRepository;

    private InMemoryBffSessionStore sessionStore;
    private BffSessionSecurityApplicationService service;

    @BeforeEach
    void setUp() {
        sessionStore = new InMemoryBffSessionStore();
        BffSessionTokenRevocationSupport revocationSupport =
                new BffSessionTokenRevocationSupport(tokenRevocation, registrationRepository);
        service = new BffSessionSecurityApplicationService(sessionStore,
                new BffSessionCookieService(properties(), null, null), revocationSupport,
                new BffCsrfTokenService(), null);
        // 未登记的注册端按"无 clientId"处理，撤销仍然执行。
        lenient().when(registrationRepository.findByRegistrationId(anyString())).thenReturn(Optional.empty());
    }

    @Test
    void listingWithoutAuthenticatedBffSessionIsUnauthorized() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/security/sessions");

        ResponseEntity<Map<String, Object>> response = service.listSessions(request);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    void listingShowsOnlyOwnSessionsWithCurrentFlaggedAndClientEvidenceMasked() {
        MockHttpServletRequest request = requestWithSession(session(CURRENT_SESSION_ID, SUBJECT,
                CURRENT_HANDLE, "203.0.113.7", CHROME_UA, Instant.now()));
        sessionStore.saveSession(otherSubjectSession());
        sessionStore.saveSession(session("session-other-device", SUBJECT, "handle-other-device",
                "198.51.100.9", FIREFOX_UA, Instant.now()));

        ResponseEntity<Map<String, Object>> response = service.listSessions(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(CURRENT_HANDLE, response.getBody().get("current"));
        List<Map<String, Object>> sessions = sessionsOf(response);
        assertEquals(2, sessions.size());
        Map<String, Object> current = sessions.get(0);
        assertEquals(CURRENT_HANDLE, current.get("publicHandle"));
        assertEquals(Boolean.TRUE, current.get("current"));
        assertEquals("Chrome", current.get("browser"));
        assertEquals("macOS", current.get("operatingSystem"));
        assertEquals(Boolean.FALSE, current.get("mobile"));
        assertEquals("203.0.*.*", current.get("maskedIp"));
        // 他人会话与原始 IP / User-Agent 绝不允许出现在响应里。
        assertFalse(String.valueOf(response.getBody()).contains("sub-2"));
        assertFalse(String.valueOf(response.getBody()).contains("203.0.113.7"));
        assertFalse(String.valueOf(response.getBody()).contains("KHTML"));
        Map<String, Object> otherDevice = sessions.get(1);
        assertEquals(Boolean.FALSE, otherDevice.get("current"));
        assertEquals("198.51.*.*", otherDevice.get("maskedIp"));
    }

    @Test
    void listingHealsLegacySessionWithoutSecurityMetadataInPlace() {
        BffSession legacy = new BffSession(CURRENT_SESSION_ID, identity(SUBJECT), "client-1", "csrf", "access",
                "refresh", "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(300), null);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/security/sessions");
        sessionStore.saveSession(legacy);
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, legacy);
        request.setRemoteAddr("203.0.113.7");

        ResponseEntity<Map<String, Object>> response = service.listSessions(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody().get("current"));
        assertNotEquals(CURRENT_SESSION_ID, response.getBody().get("current"));
        // 补齐后的会话已带主体索引回写存储，第二次查询仍然可见。
        assertEquals(1, sessionStore.findSessionsBySubject(SUBJECT).size());
    }

    @Test
    void revokingSessionByHandleRevokesItsTokensAndRemovesOnlyThatSession() {
        sessionStore.saveSession(session(CURRENT_SESSION_ID, SUBJECT, CURRENT_HANDLE,
                "203.0.113.7", CHROME_UA, Instant.now()));
        sessionStore.saveSession(session("session-other-device", SUBJECT, "handle-other-device",
                "198.51.100.9", FIREFOX_UA, Instant.now()));
        MockHttpServletRequest request = requestWithSession(
                sessionStore.findSession(CURRENT_SESSION_ID).orElseThrow(IllegalStateException::new));
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();

        ResponseEntity<Void> response = service.revokeSession(request, servletResponse, "handle-other-device");

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(tokenRevocation).revoke(eq("refresh-session-other-device"), eq(BffTokenRevocation.HINT_REFRESH_TOKEN), isNull());
        assertTrue(sessionStore.findSessionsBySubject(SUBJECT).stream()
                .allMatch(session -> session.sessionId().equals(CURRENT_SESSION_ID)));
    }

    @Test
    void revokingHandleOwnedByAnotherSubjectIsNotFound() {
        sessionStore.saveSession(session(CURRENT_SESSION_ID, SUBJECT, CURRENT_HANDLE,
                "203.0.113.7", CHROME_UA, Instant.now()));
        sessionStore.saveSession(otherSubjectSession());
        MockHttpServletRequest request = requestWithSession(
                sessionStore.findSession(CURRENT_SESSION_ID).orElseThrow(IllegalStateException::new));
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();

        ResponseEntity<Void> response = service.revokeSession(request, servletResponse, "handle-foreign");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        verify(tokenRevocation, never()).revoke(anyString(), anyString(), anyString());
        // 他人会话原样保留。
        assertEquals(1, sessionStore.findSessionsBySubject("sub-2").size());
    }

    @Test
    void revokingCurrentSessionAlsoClearsTheBrowserCookie() {
        BffSession current = session(CURRENT_SESSION_ID, SUBJECT, CURRENT_HANDLE,
                "203.0.113.7", CHROME_UA, Instant.now());
        sessionStore.saveSession(current);
        MockHttpServletRequest request = requestWithSession(current);
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();

        ResponseEntity<Void> response = service.revokeSession(request, servletResponse, CURRENT_HANDLE);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNotNull(servletResponse.getHeader("Set-Cookie"));
        assertTrue(sessionStore.findSessionsBySubject(SUBJECT).isEmpty());
    }

    @Test
    void revokingOthersKeepsCallingSessionEvenWhenTokenRevocationFails() {
        sessionStore.saveSession(session(CURRENT_SESSION_ID, SUBJECT, CURRENT_HANDLE,
                "203.0.113.7", CHROME_UA, Instant.now()));
        sessionStore.saveSession(session("session-other-device", SUBJECT, "handle-other-device",
                "198.51.100.9", FIREFOX_UA, Instant.now()));
        doThrow(new IllegalStateException("revocation endpoint down")).when(tokenRevocation)
                .revoke(anyString(), anyString(), anyString());
        MockHttpServletRequest request = requestWithSession(
                sessionStore.findSession(CURRENT_SESSION_ID).orElseThrow(IllegalStateException::new));

        ResponseEntity<Map<String, Object>> response = service.revokeOtherSessions(request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().get("revoked"));
        List<BffSession> remaining = sessionStore.findSessionsBySubject(SUBJECT);
        assertEquals(1, remaining.size());
        assertEquals(CURRENT_SESSION_ID, remaining.get(0).sessionId());
    }

    @Test
    void revokingOthersWithoutSessionIsUnauthorized() {
        MockHttpServletRequest request = new MockHttpServletRequest("DELETE", "/bff/security/sessions/others");

        ResponseEntity<Map<String, Object>> response = service.revokeOtherSessions(request);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    private static final String CHROME_UA =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";
    private static final String FIREFOX_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:127.0) Gecko/20100101 Firefox/127.0";

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> sessionsOf(ResponseEntity<Map<String, Object>> response) {
        return (List<Map<String, Object>>) response.getBody().get("sessions");
    }

    private MockHttpServletRequest requestWithSession(BffSession session) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/security/sessions");
        request.setAttribute("apollo.bff.session", session);
        return request;
    }

    private BffSession session(String sessionId, String subject, String publicHandle, String ip, String userAgent,
                               Instant lastAccessedAt) {
        BffSession session = new BffSession(sessionId, identity(subject), "client-1", "csrf",
                "access-" + sessionId, "refresh-" + sessionId, "Bearer", Instant.now().plusSeconds(60),
                Collections.emptySet(), Instant.now().plusSeconds(300), null, publicHandle,
                lastAccessedAt.minusSeconds(60), lastAccessedAt, ip, userAgent);
        return session;
    }

    private BffSession otherSubjectSession() {
        return session("session-foreign", "sub-2", "handle-foreign", "192.0.2.1", CHROME_UA, Instant.now());
    }

    private AuthenticatedIdentity identity(String subject) {
        return new AuthenticatedIdentity(
                new IdentityPrincipal(subject, "alice", "Alice", "alice@example.test", "tenant-1",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }

    private BffProperties properties() {
        BffProperties properties = new BffProperties();
        properties.setCookieName("__Host-apollo-bff");
        return properties;
    }
}
