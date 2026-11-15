package com.github.sparkzxl.oauth.bff.interfaces.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.oauth2.client.error.OAuth2ClientError;
import com.github.sparkzxl.iam.oauth2.client.error.OAuth2ClientException;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidenceStore;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenClient;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import javax.servlet.http.Cookie;
import com.github.sparkzxl.oauth.bff.application.service.BffOidcCallbackService;
import com.github.sparkzxl.oauth.bff.application.service.BffService;
import com.github.sparkzxl.oauth.bff.application.service.BffTestSupport;
import com.github.sparkzxl.oauth.bff.application.model.TenantContextDTO;
import com.github.sparkzxl.oauth.bff.domain.policy.BffTenantSwitchDenialReason;
import com.github.sparkzxl.oauth.bff.infrastructure.api.BffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.BffTenantSwitchSecurityAuditIngress;
import com.github.sparkzxl.oauth.bff.infrastructure.security.ApolloWebBffAuthenticationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionCookieService;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffTokenRevocation;
import com.github.sparkzxl.oauth.bff.infrastructure.security.InMemoryBffSessionStore;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BFFController测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@ExtendWith(MockitoExtension.class)
class BffControllerTest {

    private static final String SESSION_ID = "bff-session-id";
    private static final String REFRESH_TOKEN = "bff-refresh-token";

    private final BffProperties properties = properties();
    private final BffSessionStore sessionStore = new InMemoryBffSessionStore();
    private final BffSessionCookieService cookieService = BffTestSupport.cookieService(properties);

    @Mock
    private OidcClientRegistrationRepository registrationRepository;
    @Mock
    private BffOidcCallbackService oidcCallbackService;
    @Mock
    private ExternalLoginEvidenceStore evidenceStore;
    @Mock
    private BffTokenRevocation tokenRevocation;
    @Mock
    private OAuth2TokenClient tokenClient;
    @Mock
    private ObjectProvider<IamObservabilityEventListener> observabilityEventListenerObjectProvider;
    @Mock
    private ObjectProvider<BffTenantSwitchSecurityAuditIngress> auditIngressObjectProvider;

    private BffController controller;

    @Test
    void loginRejectsUnsupportedPromptValuesAtHttpBoundary() {
        String[] unsupported = {"none", "select_account", "logins", "none login", "consent select_account"};

        for (String prompt : unsupported) {
            ResponseEntity<Void> response = controller.login("/", prompt);

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), "prompt=" + prompt + " must fail closed");
        }
    }

    @Test
    void loginAcceptsWhitelistedConsentPromptAndKeepsTheSameControlledTransaction() {
        BffService service = org.mockito.Mockito.mock(BffService.class);
        when(service.login("/", "consent")).thenReturn(ResponseEntity.status(HttpStatus.SEE_OTHER).build());

        ResponseEntity<Void> response = new BffController(service).login("/", "consent");

        assertEquals(HttpStatus.SEE_OTHER, response.getStatusCode());
        verify(service).login("/", "consent");
    }

    @Test
    void loginKeepsTheSilentSsoTransactionWhenNoPromptIsRequested() {
        BffService service = org.mockito.Mockito.mock(BffService.class);
        when(service.login("/", null)).thenReturn(ResponseEntity.status(HttpStatus.SEE_OTHER).build());

        ResponseEntity<Void> response = new BffController(service).login("/", null);

        assertEquals(HttpStatus.SEE_OTHER, response.getStatusCode());
        verify(service).login("/", null);
    }

    @BeforeEach
    void setUp() {
        controller = new BffController(service());
    }

    @Test
    void sessionReturnsIdentityAndCsrfTokenFromBffAttributes() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        BffSession session = session();
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE,
                identity());
        MockHttpServletResponse response = new MockHttpServletResponse();

        Object body = controller.session(request, response).getBody();

        assertNotNull(body);
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) body;
        assertEquals("csrf-token", result.get("csrf_token"));
        assertEquals("sub-1", result.get("sub"));
        assertEquals("alice", result.get("preferred_username"));
        assertEquals("Alice Zhang", result.get("name"));
        assertEquals("Ali", result.get("nickname"));
        assertNull(result.get("username"));
        assertNull(result.get("tenant_id"));
        assertEquals("master", result.get("userType"));
        assertEquals("管理端用户", result.get("userTypeName"));
        assertEquals("a****e@example.com", result.get("email"));
        assertEquals("138****8000", result.get("phone_number"));
        assertEquals(true, result.get("can_switch_tenant"));
    }

    @Test
    void sessionDoesNotFallbackDisplayNameIntoTheOidcNameClaim() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        AuthenticatedIdentity identity = identityWithoutOidcName(OauthConstant.APP_ID_MASTER);
        BffSession session = new BffSession(SESSION_ID, identity, OauthConstant.APP_ID_MASTER, "csrf-token",
                "access", REFRESH_TOKEN, "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), null);
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE, identity);
        MockHttpServletResponse response = new MockHttpServletResponse();

        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) controller.session(request, response).getBody();

        assertEquals("alice", result.get("preferred_username"));
        assertNull(result.get("name"));
        assertEquals("Ali", result.get("nickname"));
    }

    @Test
    void sessionAnswersUnauthorizedAndDropsTheSessionWhenAssemblyFails() throws Exception {
        BffAdminApiClient adminApiClient = org.mockito.Mockito.mock(BffAdminApiClient.class);
        HttpHeaders downstreamHeaders = new HttpHeaders();
        downstreamHeaders.setContentType(MediaType.APPLICATION_JSON);
        org.mockito.Mockito.doReturn(new ResponseEntity<>(
                        new ObjectMapper().readTree("{\"code\":401,\"message\":\"用户登录已过期\",\"success\":false,"
                                + "\"errorMessage\":\"登录用户不存在\"}"),
                        downstreamHeaders, HttpStatus.OK))
                .when(adminApiClient).forward(any(), any(), any(), any(), any(), any());
        controller = new BffController(service(adminApiClient));
        sessionStore.saveSession(session());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        request.setCookies(new Cookie("__Host-apollo-bff", SESSION_ID));
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session());
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE,
                identity());
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<?> result = controller.session(request, response);

        assertEquals(HttpStatus.UNAUTHORIZED, result.getStatusCode());
        assertNull(result.getBody());
        assertFalse(sessionStore.findSession(SESSION_ID).isPresent(), "BFF session must be removed");
        assertNotNull(response.getHeader("Set-Cookie"));
        assertTrue(response.getHeader("Set-Cookie").startsWith("__Host-apollo-bff=;"));
    }

    @Test
    void sessionAnswersUnauthorizedWhenTheAdminCallItselfFails() {
        BffAdminApiClient adminApiClient = org.mockito.Mockito.mock(BffAdminApiClient.class);
        org.mockito.Mockito.doReturn(new ResponseEntity<>("{}".getBytes(), HttpStatus.INTERNAL_SERVER_ERROR))
                .when(adminApiClient).forward(any(), any(), any(), any(), any(), any());
        controller = new BffController(service(adminApiClient));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session());
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE,
                identity());
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<?> result = controller.session(request, response);

        assertEquals(HttpStatus.UNAUTHORIZED, result.getStatusCode());
        assertNull(result.getBody());
        assertNotNull(response.getHeader("Set-Cookie"));
        assertTrue(response.getHeader("Set-Cookie").startsWith("__Host-apollo-bff=;"));
    }

    @Test
    void sessionDoesNotExposeMutableSelectedTenantAsIdentityTenantAfterSwitch() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        BffSession session = session().withSelectedTenantId("tenant-2");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE,
                session.identity());
        MockHttpServletResponse response = new MockHttpServletResponse();

        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) controller.session(request, response).getBody();

        assertNotNull(result);
        assertNull(result.get("tenant_id"));
        assertNull(result.get("current_tenant_id"));
    }

    @Test
    void sessionDisablesTenantSwitchingForAUserOutsideTheMasterTenant() {
        Map<String, Object> claims = new java.util.LinkedHashMap<>();
        claims.put("userType", "master");
        claims.put("can_switch_tenant", true);
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("sub-1", "alice", "Alice", "alice@example.com", "tenant-1",
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
        BffSession session = new BffSession(SESSION_ID, identity, OauthConstant.APP_ID_MASTER,
                "csrf-token", "access", REFRESH_TOKEN, "Bearer", Instant.now().plusSeconds(60),
                Collections.emptySet(), Instant.now().plusSeconds(60), "tenant-1");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE,
                identity);
        MockHttpServletResponse response = new MockHttpServletResponse();

        Object body = controller.session(request, response).getBody();

        assertNotNull(body);
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) body;
        assertEquals(false, result.get("can_switch_tenant"));
    }

    @Test
    void tenantContextPersistsTheMostRecentlySelectedTenantInTheBffSession() {
        BffSession session = session();
        sessionStore.saveSession(session);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/change-tenant");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);

        HttpStatus status = controller.tenantContext(new TenantContextDTO("tenant-2"), request)
                .getStatusCode();

        assertEquals(HttpStatus.NO_CONTENT, status);
        assertEquals("tenant-2", sessionStore.findSession(SESSION_ID).get().selectedTenantId());
    }

    @Test
    void tenantContextDoesNotPersistSelectionWhenReliableAuditIngressFails() {
        BffTenantSwitchSecurityAuditIngress auditIngress = org.mockito.Mockito.mock(
                BffTenantSwitchSecurityAuditIngress.class);
        when(auditIngressObjectProvider.getIfAvailable()).thenReturn(auditIngress);
        org.mockito.Mockito.doThrow(new IllegalStateException("audit ingress unavailable"))
                .when(auditIngress).publish(any(BffSession.class), eq("tenant-2"));
        controller = new BffController(service());
        BffSession session = session().withSelectedTenantId("tenant-original");
        sessionStore.saveSession(session);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/change-tenant");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);

        HttpStatus status = controller.tenantContext(new TenantContextDTO("tenant-2"), request)
                .getStatusCode();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, status);
        assertEquals("tenant-original", sessionStore.findSession(SESSION_ID).get().selectedTenantId());
        verify(auditIngress).publish(any(BffSession.class), eq("tenant-2"));
    }

    @Test
    void tenantContextRejectsANonManagementBffRegistration() {
        BffTenantSwitchSecurityAuditIngress auditIngress = org.mockito.Mockito.mock(
                BffTenantSwitchSecurityAuditIngress.class);
        when(auditIngressObjectProvider.getIfAvailable()).thenReturn(auditIngress);
        controller = new BffController(service());
        BffSession session = new BffSession(SESSION_ID, identity(), "other-client", "csrf-token", "access",
                REFRESH_TOKEN, "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), null);
        sessionStore.saveSession(session);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/change-tenant");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);

        HttpStatus status = controller.tenantContext(new TenantContextDTO("tenant-2"), request)
                .getStatusCode();

        assertEquals(HttpStatus.FORBIDDEN, status);
        assertNull(sessionStore.findSession(SESSION_ID).get().selectedTenantId());
        verify(auditIngress).publishDenied(session, "tenant-2",
                BffTenantSwitchDenialReason.NON_MANAGEMENT_REGISTRATION);
    }

    @Test
    void tenantContextRejectsAUserOutsideTheMasterTenant() {
        BffTenantSwitchSecurityAuditIngress auditIngress = org.mockito.Mockito.mock(
                BffTenantSwitchSecurityAuditIngress.class);
        when(auditIngressObjectProvider.getIfAvailable()).thenReturn(auditIngress);
        controller = new BffController(service());
        BffSession session = new BffSession(SESSION_ID, identity("tenant-1"),
                OauthConstant.APP_ID_MASTER, "csrf-token", "access", REFRESH_TOKEN, "Bearer",
                Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), "tenant-original");
        sessionStore.saveSession(session);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/change-tenant");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);

        HttpStatus status = controller.tenantContext(new TenantContextDTO("tenant-2"), request)
                .getStatusCode();

        assertEquals(HttpStatus.FORBIDDEN, status);
        assertEquals("tenant-original", sessionStore.findSession(SESSION_ID).get().selectedTenantId());
        verify(auditIngress).publishDenied(session, "tenant-2",
                BffTenantSwitchDenialReason.ACTOR_OUTSIDE_MASTER_TENANT);
    }

    @Test
    void tenantContextRejectsAMasterTenantUserWithoutMasterUserType() {
        BffTenantSwitchSecurityAuditIngress auditIngress = org.mockito.Mockito.mock(
                BffTenantSwitchSecurityAuditIngress.class);
        when(auditIngressObjectProvider.getIfAvailable()).thenReturn(auditIngress);
        controller = new BffController(service());
        AuthenticatedIdentity nonMasterUserType = new AuthenticatedIdentity(
                new IdentityPrincipal("sub-1", "alice", "Alice", "alice@example.com", OauthConstant.APP_ID_MASTER,
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.singletonMap("userType", "tenant"));
        BffSession session = new BffSession(SESSION_ID, nonMasterUserType,
                OauthConstant.APP_ID_MASTER, "csrf-token", "access", REFRESH_TOKEN, "Bearer",
                Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), "tenant-original");
        sessionStore.saveSession(session);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/change-tenant");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);

        HttpStatus status = controller.tenantContext(new TenantContextDTO("tenant-2"), request)
                .getStatusCode();

        assertEquals(HttpStatus.FORBIDDEN, status);
        assertEquals("tenant-original", sessionStore.findSession(SESSION_ID).get().selectedTenantId());
        verify(auditIngress).publishDenied(session, "tenant-2",
                BffTenantSwitchDenialReason.ACTOR_NOT_MASTER_USER_TYPE);
    }

    @Test
    void tenantContextReturnsServiceUnavailableWhenDenialAuditIngressFails() {
        BffTenantSwitchSecurityAuditIngress auditIngress = org.mockito.Mockito.mock(
                BffTenantSwitchSecurityAuditIngress.class);
        when(auditIngressObjectProvider.getIfAvailable()).thenReturn(auditIngress);
        org.mockito.Mockito.doThrow(new IllegalStateException("audit ingress unavailable"))
                .when(auditIngress).publishDenied(any(BffSession.class), eq("tenant-2"),
                        eq(BffTenantSwitchDenialReason.ACTOR_NOT_MASTER_USER_TYPE));
        controller = new BffController(service());
        AuthenticatedIdentity nonMasterUserType = new AuthenticatedIdentity(
                new IdentityPrincipal("sub-1", "alice", "Alice", "alice@example.com", OauthConstant.APP_ID_MASTER,
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.singletonMap("userType", "tenant"));
        BffSession session = new BffSession(SESSION_ID, nonMasterUserType,
                OauthConstant.APP_ID_MASTER, "csrf-token", "access", REFRESH_TOKEN, "Bearer",
                Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), "tenant-original");
        sessionStore.saveSession(session);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/change-tenant");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);

        HttpStatus status = controller.tenantContext(new TenantContextDTO("tenant-2"), request)
                .getStatusCode();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, status);
        assertEquals("tenant-original", sessionStore.findSession(SESSION_ID).get().selectedTenantId());
        verify(auditIngress).publishDenied(session, "tenant-2",
                BffTenantSwitchDenialReason.ACTOR_NOT_MASTER_USER_TYPE);
    }

    @Test
    void tenantContextKeepsLegacyForbiddenWhenDenialAuditIsDisabled() {
        when(auditIngressObjectProvider.getIfAvailable()).thenReturn(null);
        controller = new BffController(service());
        BffSession session = new BffSession(SESSION_ID, identity("tenant-1"),
                OauthConstant.APP_ID_MASTER, "csrf-token", "access", REFRESH_TOKEN, "Bearer",
                Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), "tenant-original");
        sessionStore.saveSession(session);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/change-tenant");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);

        HttpStatus status = controller.tenantContext(new TenantContextDTO("tenant-2"), request)
                .getStatusCode();

        assertEquals(HttpStatus.FORBIDDEN, status);
        assertEquals("tenant-original", sessionStore.findSession(SESSION_ID).get().selectedTenantId());
    }

    @Test
    void sessionRejectsWithoutBffAttributes() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        MockHttpServletResponse response = new MockHttpServletResponse();

        HttpStatus status = controller.session(request, response).getStatusCode();

        assertEquals(HttpStatus.UNAUTHORIZED, status);
        assertNotNull(response.getHeader("Set-Cookie"));
    }

    @Test
    void sessionRejectsAndClearsCookieWhenIdentityCannotBeLoaded() {
        sessionStore.saveSession(session());
        when(registrationRepository.findByRegistrationId(OauthConstant.APP_ID_MASTER))
                .thenReturn(Optional.empty());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/session");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session());
        request.setCookies(new Cookie("__Host-apollo-bff", SESSION_ID));
        MockHttpServletResponse response = new MockHttpServletResponse();

        HttpStatus status = controller.session(request, response).getStatusCode();

        assertEquals(HttpStatus.UNAUTHORIZED, status);
        verify(tokenRevocation).revoke(REFRESH_TOKEN, BffTokenRevocation.HINT_REFRESH_TOKEN, null);
        assertFalse(sessionStore.findSession(SESSION_ID).isPresent(), "BFF session must be removed");
        assertNotNull(response.getHeader("Set-Cookie"));
        assertTrue(response.getHeader("Set-Cookie").startsWith("__Host-apollo-bff=;"));
    }

    @Test
    void callbackFailureRevokesAndClearsExistingBffSession() {
        sessionStore.saveSession(session());
        when(registrationRepository.findByRegistrationId(OauthConstant.APP_ID_MASTER))
                .thenReturn(Optional.of(registration()));
        when(oidcCallbackService.complete(any())).thenThrow(
                new OAuth2ClientException(new OAuth2ClientError("access_denied", "user canceled", null)));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/callback");
        request.setCookies(new Cookie("__Host-apollo-bff", SESSION_ID));
        MockHttpServletResponse response = new MockHttpServletResponse();

        ResponseEntity<Void> callback = controller.callback(null, "state-1", "access_denied", "user canceled",
                request, response);

        assertEquals("https://console.example.com/403?auth_error=authorization_denied",
                callback.getHeaders().getFirst("Location"));
        verify(tokenRevocation).revoke(REFRESH_TOKEN, BffTokenRevocation.HINT_REFRESH_TOKEN, "bff-client");
        assertFalse(sessionStore.findSession(SESSION_ID).isPresent(), "BFF session must be removed");
        assertNotNull(response.getHeader("Set-Cookie"));
        assertTrue(response.getHeader("Set-Cookie").startsWith("__Host-apollo-bff=;"));
    }

    @Test
    void exposesBffLoginAndCallbackOutsideTheAuthorizationServerNamespace() throws Exception {
        Method login = BffController.class.getDeclaredMethod("login", String.class, String.class);
        Method callback = BffController.class.getDeclaredMethod("callback", String.class, String.class,
                String.class, String.class, javax.servlet.http.HttpServletRequest.class,
                javax.servlet.http.HttpServletResponse.class);

        assertEquals("/login", login.getAnnotation(GetMapping.class).value()[0]);
        assertEquals("/callback", callback.getAnnotation(GetMapping.class).value()[0]);
    }

    private BffSession session() {
        return new BffSession(SESSION_ID, identity(), OauthConstant.APP_ID_MASTER, "csrf-token", "access",
                REFRESH_TOKEN, "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), null);
    }

    private AuthenticatedIdentity identity() {
        return identity(OauthConstant.APP_ID_MASTER);
    }

    private AuthenticatedIdentity identity(String tenantId) {
        Map<String, Object> claims = new java.util.LinkedHashMap<>();
        claims.put("name", "Alice Zhang");
        claims.put("nickname", "Ali");
        claims.put("userType", "master");
        claims.put("userTypeName", "管理端用户");
        claims.put("phone_number", "138****8000");
        return new AuthenticatedIdentity(
                new IdentityPrincipal("sub-1", "alice", "Ali", "a****e@example.com", tenantId,
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
    }

    private AuthenticatedIdentity identityWithoutOidcName(String tenantId) {
        Map<String, Object> claims = new java.util.LinkedHashMap<>();
        claims.put("nickname", "Ali");
        return new AuthenticatedIdentity(
                new IdentityPrincipal("sub-1", "alice", "Ali", "a****e@example.com", tenantId,
                        Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
    }

    private BffService service() {
        return service(null);
    }

    private BffService service(BffAdminApiClient adminApiClient) {
        return BffTestSupport.service(properties, sessionStore, cookieService, registrationRepository,
                null, null, null, oidcCallbackService, evidenceStore, tokenClient, tokenRevocation,
                observabilityEventListenerObjectProvider, auditIngressObjectProvider, adminApiClient);
    }

    private OidcClientRegistration registration() {
        OAuth2ClientRegistration oauth2 = new OAuth2ClientRegistration(OauthConstant.APP_ID_MASTER, "bff-client",
                "secret", java.net.URI.create("https://issuer.example.com/oauth/authorize"),
                java.net.URI.create("https://issuer.example.com/oauth/token"), null, "client_secret_post",
                Collections.singleton("openid"));
        return new OidcClientRegistration(oauth2, java.net.URI.create("https://issuer.example.com"),
                java.net.URI.create("https://issuer.example.com/oauth/jwks"), "RS256");
    }

    private static BffProperties properties() {
        BffProperties properties = new BffProperties();
        properties.setEnabled(true);
        return properties;
    }
}
