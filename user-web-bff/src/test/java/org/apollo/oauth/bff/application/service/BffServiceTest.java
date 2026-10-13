package org.apollo.oauth.bff.application.service;

import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.oauth2.client.authorization.InMemoryOAuth2AuthorizationSessionStore;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationRequestFactory;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationSessionStore;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationUrlBuilder;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2CallbackStateException;
import com.github.sparkzxl.iam.oauth2.client.authorization.PkceGenerator;
import com.github.sparkzxl.iam.oauth2.client.error.OAuth2ClientError;
import com.github.sparkzxl.iam.oauth2.client.error.OAuth2ClientException;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidence;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidenceStore;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenClient;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenRequest;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenResponse;
import com.github.sparkzxl.iam.oidc.client.OidcAuthorizationRequestService;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import com.github.sparkzxl.iam.oidc.client.flow.OidcProtocolCompletion;
import java.net.URI;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.apollo.oauth.bff.infrastructure.audit.BffTenantSwitchSecurityAuditIngress;
import org.apollo.oauth.bff.infrastructure.security.BffProperties;
import org.apollo.oauth.bff.infrastructure.security.BffSession;
import org.apollo.oauth.bff.infrastructure.security.BffSessionStore;
import org.apollo.oauth.bff.infrastructure.security.BffTokenRevocation;
import org.apollo.oauth.bff.infrastructure.security.InMemoryBffSessionStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BFF服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@ExtendWith(MockitoExtension.class)
class BffServiceTest {

    private static final String SESSION_ID = "session-1";
    private final BffProperties properties = properties();
    private final BffSessionStore sessionStore = new InMemoryBffSessionStore();

    @Mock
    private OidcClientRegistrationRepository registrationRepository;
    @Mock
    private BffOidcCallbackService oidcCallbackService;
    @Mock
    private ExternalLoginEvidenceStore evidenceStore;
    @Mock
    private OAuth2TokenClient tokenClient;
    @Mock
    private BffTokenRevocation tokenRevocation;
    @Mock
    private ObjectProvider<IamObservabilityEventListener> observabilityListenerProvider;

    private BffService service;
    private BffTokenApplicationService tokenService;

    @BeforeEach
    void setUp() {
        service = service();
        tokenService = BffTestSupport.tokenService(properties, sessionStore,
                registrationRepository, tokenClient);
    }

    @Test
    void refreshesExpiredAccessTokenAndPersistsRotatedRefreshToken() {
        BffSession expired = session(Instant.now().minusSeconds(1));
        sessionStore.saveSession(expired);
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(registration()));
        when(tokenClient.exchange(org.mockito.ArgumentMatchers.any(OAuth2TokenRequest.class)))
                .thenReturn(new OAuth2TokenResponse("new-access", "new-refresh", "Bearer",
                        Instant.now().plusSeconds(3600), Collections.singleton("openid"), Collections.emptyMap()));

        BffSessionRefreshResult refreshed = tokenService.refreshIfNecessary(expired);

        assertTrue(refreshed.session().isPresent());
        assertEquals("new-access", refreshed.session().get().accessToken());
        assertEquals("new-refresh", refreshed.session().get().refreshToken());
        assertEquals("tenant-1", refreshed.session().get().selectedTenantId());
        assertEquals("new-refresh", sessionStore.findSession(SESSION_ID).get().refreshToken());
        ArgumentCaptor<OAuth2TokenRequest> request = ArgumentCaptor.forClass(OAuth2TokenRequest.class);
        verify(tokenClient).exchange(request.capture());
        assertEquals(OAuth2Grant.REFRESH_TOKEN, request.getValue().grantType());
        // 强类型 refresh 请求：refresh_token 只能由框架按 grant 写入，不再经由扩展参数 Map
        assertEquals("refresh-1", request.getValue().refreshToken());
        assertTrue(request.getValue().extensionParameters().isEmpty());
    }

    @Test
    void keepsUsableAccessTokenWithoutCallingTokenEndpoint() {
        BffSession active = session(Instant.now().plusSeconds(3600));
        sessionStore.saveSession(active);

        BffSessionRefreshResult result = tokenService.refreshIfNecessary(active);

        assertTrue(result.session().isPresent());
        assertEquals(active.accessToken(), result.session().get().accessToken());
        verify(tokenClient, never()).exchange(org.mockito.ArgumentMatchers.any(OAuth2TokenRequest.class));
    }

    @Test
    void removesSessionWhenRefreshTokenGrantFails() {
        BffSession expired = session(Instant.now().minusSeconds(1));
        sessionStore.saveSession(expired);
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(registration()));
        when(tokenClient.exchange(org.mockito.ArgumentMatchers.any(OAuth2TokenRequest.class)))
                .thenThrow(new IllegalStateException("invalid_grant"));

        BffSessionRefreshResult result = tokenService.refreshIfNecessary(expired);

        assertFalse(result.session().isPresent());
        assertTrue(result.shouldClearSessionCookie());
        assertFalse(sessionStore.findSession(SESSION_ID).isPresent());
    }

    @Test
    void retainsCookieWhenAnotherRequestIsRefreshingTheSameSession() {
        BffSession expired = session(Instant.now().minusSeconds(1));
        sessionStore.saveSession(expired);
        assertTrue(sessionStore.tryAcquireRefreshLock(SESSION_ID, "other-request", properties.getRefreshLockTtl()));

        BffSessionRefreshResult result = tokenService.refreshIfNecessary(expired);

        assertFalse(result.session().isPresent());
        assertFalse(result.shouldClearSessionCookie());
        verify(tokenClient, never()).exchange(org.mockito.ArgumentMatchers.any(OAuth2TokenRequest.class));
        sessionStore.releaseRefreshLock(SESSION_ID, "other-request");
    }

    @Test
    void loginAddsPromptLoginOnlyForExplicitReauthenticationRecovery() {
        properties.setRegistrationId("apollo-user-web");
        OidcClientRegistration registration = loginRegistration();
        when(registrationRepository.findByRegistrationId("apollo-user-web")).thenReturn(Optional.of(registration));
        BffService loginService = loginService();

        ResponseEntity<Void> response = loginService.login("/", "login");

        assertEquals(303, response.getStatusCodeValue());
        String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
        assertNotNull(location);
        assertTrue(location.contains("prompt=login"));
        assertTrue(location.contains("nonce="));
        assertTrue(location.contains("code_challenge_method=S256"));
    }

    @Test
    void loginKeepsSilentSsoWhenNoPromptIsRequested() {
        properties.setRegistrationId("apollo-user-web");
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(loginRegistration()));

        ResponseEntity<Void> response = loginService().login("/", null);

        String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
        assertNotNull(location);
        assertFalse(location.contains("prompt="));
        assertTrue(location.contains("nonce="));
    }

    @Test
    void loginReusesTheSameControlledTransactionForPromptConsent() {
        properties.setRegistrationId("apollo-user-web");
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(loginRegistration()));

        ResponseEntity<Void> response = loginService().login("/", "consent");

        assertEquals(303, response.getStatusCodeValue());
        String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
        assertNotNull(location);
        assertTrue(location.contains("prompt=consent"));
        assertFalse(location.contains("prompt=login"));
        // 同一受控登录事务：仍由框架生成 state / nonce / PKCE，并保存服务端 return path
        assertTrue(location.contains("nonce="));
        assertTrue(location.contains("code_challenge_method=S256"));
        assertEquals("/", sessionStore.consumeReturnTo(stateParameter(location)).orElse(null));
    }

    @Test
    void loginTrimsTheSingleWhitelistedPromptValue() {
        properties.setRegistrationId("apollo-user-web");
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(loginRegistration()));

        ResponseEntity<Void> response = loginService().login("/", "  consent  ");

        String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
        assertNotNull(location);
        assertTrue(location.contains("prompt=consent"), "首尾空白必须裁剪后透传: " + location);
        assertFalse(location.contains("prompt=+consent"));
    }

    @Test
    void loginUsesOnlyTheConfiguredRegistrationAndDoesNotAcceptTenantInput() {
        properties.setRegistrationId("apollo-user-web");
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(loginRegistration()));

        ResponseEntity<Void> response = loginService().login("/", null);

        assertEquals(303, response.getStatusCodeValue());
        String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
        assertNotNull(location);
        assertTrue(location.startsWith("https://issuer.example.test/oauth/authorize?"));
        assertTrue(location.contains("client_id=bff-client"));
        assertFalse(location.contains("tenant="));
        verify(registrationRepository).findByRegistrationId("apollo-user-web");
    }

    @Test
    void loginPersistsOnlySanitizedReturnPathsForCallback() {
        properties.setRegistrationId("apollo-user-web");
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(loginRegistration()));
        BffService service = loginService();

        String safeLocation = service.login("/users?from=login", null)
                .getHeaders().getFirst(HttpHeaders.LOCATION);
        assertEquals("/users?from=login", sessionStore.consumeReturnTo(stateParameter(safeLocation))
                .orElse(null));

        String externalLocation = service.login("https://evil.example.test/phish", null)
                .getHeaders().getFirst(HttpHeaders.LOCATION);
        assertEquals("/", sessionStore.consumeReturnTo(stateParameter(externalLocation)).orElse(null));
    }

    @Test
    void loginRejectsUnsupportedPromptValues() {
        properties.setRegistrationId("apollo-user-web");

        assertThrows(IllegalArgumentException.class, () -> loginService().login("/", "none"));
        assertThrows(IllegalArgumentException.class, () -> loginService().login("/", "select_account"));
        // 多值列表不在已核定范围：管理端入口只接受单值 login / consent
        assertThrows(IllegalArgumentException.class, () -> loginService().login("/", "login consent"));
    }

    @Test
    void createsBffSessionFromAtomicallyConsumedOidcEvidence() {
        properties.setRegistrationId("apollo-user-web");
        OidcClientRegistration registration = registration();
        OidcProtocolCompletion completion = new OidcProtocolCompletion("apollo-user-web", "sub-1", "evidence-1");
        OAuth2TokenResponse tokenResponse = new OAuth2TokenResponse("access-1", "refresh-1", "Bearer",
                Instant.now().plusSeconds(3600), Collections.singleton("openid"), Collections.emptyMap());
        Map<String, Object> verifiedClaims = new LinkedHashMap<>();
        verifiedClaims.put("preferred_username", "alice");
        verifiedClaims.put("tenant_id", "master");
        verifiedClaims.put("userType", "master");
        ExternalLoginEvidence evidence = new ExternalLoginEvidence("apollo-user-web", null, "sub-1", tokenResponse,
                verifiedClaims, Instant.now().plusSeconds(60));
        when(registrationRepository.findByRegistrationId("apollo-user-web")).thenReturn(Optional.of(registration));
        when(oidcCallbackService.complete(org.mockito.ArgumentMatchers.any())).thenReturn(completion);
        when(evidenceStore.consume("evidence-1")).thenReturn(Optional.of(evidence));

        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        org.springframework.http.ResponseEntity<Void> response = service.callback("code-1", "state-1", null, null,
                new MockHttpServletRequest(), servletResponse);

        assertEquals(303, response.getStatusCodeValue());
        String setCookie = servletResponse.getHeader("Set-Cookie");
        assertNotNull(setCookie);
        String sessionId = setCookie.substring("__Host-apollo-bff=".length(), setCookie.indexOf(';'));
        assertEquals("sub-1", sessionStore.findSession(sessionId).get().identity().principal().subject());
        assertEquals("alice", sessionStore.findSession(sessionId).get().identity().principal().username());
        assertEquals("master", sessionStore.findSession(sessionId).get().identity().principal().tenantId());
        assertEquals("master", sessionStore.findSession(sessionId).get().identity().claims().get("userType"));
        verify(evidenceStore).consume("evidence-1");
    }

    @Test
    void mapsInvalidClientCallbackToSafeFrontendFailureWithCorrelationReference() {
        properties.setRegistrationId("apollo-user-web");
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(registration()));
        when(oidcCallbackService.complete(org.mockito.ArgumentMatchers.any())).thenThrow(
                new OAuth2ClientException(new OAuth2ClientError("invalid_client",
                        "Client authentication failed", null)));
        CorrelationContext.set("callback-correlation");
        try {
            ResponseEntity<Void> response = service.callback(null, "state-1", "invalid_client",
                    "Client authentication failed", new MockHttpServletRequest(), new MockHttpServletResponse());

            assertEquals(303, response.getStatusCodeValue());
            String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
            assertEquals("https://console.example.com/403?auth_error=client_configuration_failed"
                    + "&reference=callback-correlation", location);
            assertFalse(location.contains("Client authentication failed"));
            ArgumentCaptor<com.github.sparkzxl.iam.oidc.client.flow.OidcLoginAuthenticationRequest> request =
                    ArgumentCaptor.forClass(com.github.sparkzxl.iam.oidc.client.flow.OidcLoginAuthenticationRequest.class);
            verify(oidcCallbackService).complete(request.capture());
            assertEquals("invalid_client", request.getValue().callbackRequest().error());
        } finally {
            CorrelationContext.clear();
        }
    }

    @Test
    void preservesExistingSessionWhenCallbackStateIsInvalid() {
        properties.setRegistrationId("apollo-user-web");
        sessionStore.saveSession(session(Instant.now().plusSeconds(3600)));
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(registration()));
        when(oidcCallbackService.complete(org.mockito.ArgumentMatchers.any())).thenThrow(
                new OAuth2CallbackStateException("oauth2_invalid_state", "OAuth2 state is invalid or expired"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new javax.servlet.http.Cookie("__Host-apollo-bff", SESSION_ID));
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();

        ResponseEntity<Void> response = service.callback(null, "forged-state", "invalid_client",
                "Client authentication failed", request, servletResponse);

        assertEquals(303, response.getStatusCodeValue());
        assertEquals("https://console.example.com/403?auth_error=callback_invalid",
                response.getHeaders().getFirst(HttpHeaders.LOCATION));
        assertTrue(sessionStore.findSession(SESSION_ID).isPresent());
        assertNull(servletResponse.getHeader("Set-Cookie"));
    }

    @Test
    void loginAndCallbackCanRunOnSeparateBffInstancesWithSharedDistributedState() {
        properties.setRegistrationId("apollo-user-web");
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(loginRegistration()));
        BffService loginNode = service(oidcAuthorizationRequestService(sessionStore),
                new OAuth2AuthorizationUrlBuilder());

        String authorizationLocation = loginNode.login("/users?from=login", null)
                .getHeaders().getFirst(HttpHeaders.LOCATION);
        String state = stateParameter(authorizationLocation);
        assertTrue(sessionStore.consume(state).isPresent());

        OidcProtocolCompletion completion = new OidcProtocolCompletion("apollo-user-web", "sub-1", "evidence-1");
        OAuth2TokenResponse tokenResponse = new OAuth2TokenResponse("access-1", "refresh-1", "Bearer",
                Instant.now().plusSeconds(3600), Collections.singleton("openid"), Collections.emptyMap());
        Map<String, Object> verifiedClaims = new LinkedHashMap<>();
        verifiedClaims.put("preferred_username", "alice");
        verifiedClaims.put("tenant_id", "master");
        verifiedClaims.put("userType", "master");
        ExternalLoginEvidence evidence = new ExternalLoginEvidence("apollo-user-web", null, "sub-1", tokenResponse,
                verifiedClaims, Instant.now().plusSeconds(60));
        when(oidcCallbackService.complete(org.mockito.ArgumentMatchers.any())).thenReturn(completion);
        when(evidenceStore.consume("evidence-1")).thenReturn(Optional.of(evidence));
        BffService callbackNode = service();
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();

        ResponseEntity<Void> response = callbackNode.callback("code-1", state, null, null,
                new MockHttpServletRequest(), servletResponse);

        assertEquals(303, response.getStatusCodeValue());
        assertEquals("https://console.example.com/users?from=login",
                response.getHeaders().getFirst(HttpHeaders.LOCATION));
        String setCookie = servletResponse.getHeader("Set-Cookie");
        assertNotNull(setCookie);
        String sessionId = setCookie.substring("__Host-apollo-bff=".length(), setCookie.indexOf(';'));
        assertEquals("sub-1", sessionStore.findSession(sessionId).get().identity().principal().subject());
        assertFalse(sessionStore.consumeReturnTo(state).isPresent());
        assertFalse(sessionStore.consume(state).isPresent());
    }

    private BffSession session(Instant accessTokenExpiresAt) {
        return new BffSession(SESSION_ID, identity(), "apollo-user-web", "csrf", "access-1", "refresh-1",
                "Bearer", accessTokenExpiresAt, Collections.singleton("openid"), Instant.now().plusSeconds(7200),
                "tenant-1");
    }

    private BffService loginService() {
        return service(oidcAuthorizationRequestService(
                        new InMemoryOAuth2AuthorizationSessionStore()),
                new OAuth2AuthorizationUrlBuilder());
    }

    private BffService service() {
        return service(null, null);
    }

    private BffService service(OidcAuthorizationRequestService oidcAuthorizationRequestService,
                               OAuth2AuthorizationUrlBuilder urlBuilder) {
        return BffTestSupport.service(properties, sessionStore,
                BffTestSupport.cookieService(properties), registrationRepository,
                oidcAuthorizationRequestService, urlBuilder, oidcCallbackService, evidenceStore,
                tokenClient, tokenRevocation, observabilityListenerProvider,
                auditIngressProvider(), null);
    }

    /**
     * 构建使用共享授权会话存储的 OIDC 授权发起服务
     *
     * @param sessionStore 共享授权会话存储
     * @return OIDC 授权发起服务
     */
    private OidcAuthorizationRequestService oidcAuthorizationRequestService(
            OAuth2AuthorizationSessionStore sessionStore) {
        return new OidcAuthorizationRequestService(
                new OAuth2AuthorizationRequestFactory(sessionStore, new PkceGenerator()),
                new OAuth2AuthorizationUrlBuilder());
    }

    private OidcClientRegistration loginRegistration() {
        OAuth2ClientRegistration oauth2 = OAuth2ClientRegistration.builder("apollo-user-web")
                .clientId("bff-client")
                .clientSecret("secret")
                .authorizationEndpoint(URI.create("https://issuer.example.test/oauth/authorize"))
                .tokenEndpoint(URI.create("https://issuer.example.test/oauth/token"))
                .redirectUri(URI.create("https://console.example.test/api/bff/callback"))
                .clientAuthenticationMethod("client_secret_post")
                .defaultScopes(Collections.singleton("openid"))
                .build();
        return new OidcClientRegistration(oauth2, URI.create("https://issuer.example.test"),
                URI.create("https://issuer.example.test/oauth/jwks"), "RS256");
    }

    private AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(new IdentityPrincipal("sub-1", "alice", "Alice",
                "alice@example.test", null, Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }

    private OidcClientRegistration registration() {
        OAuth2ClientRegistration oauth2 = new OAuth2ClientRegistration("apollo-user-web", "bff-client", "secret",
                URI.create("https://issuer.example.test/oauth/authorize"),
                URI.create("https://issuer.example.test/oauth/token"), null,
                "client_secret_post", Collections.singleton("openid"));
        return new OidcClientRegistration(oauth2, URI.create("https://issuer.example.test"),
                URI.create("https://issuer.example.test/oauth/jwks"), "RS256");
    }

    private BffProperties properties() {
        BffProperties result = new BffProperties();
        result.setEnabled(true);
        result.setTokenRefreshSkew(java.time.Duration.ZERO);
        return result;
    }

    private String stateParameter(String location) {
        for (String parameter : URI.create(location).getRawQuery().split("&")) {
            if (parameter.startsWith("state=")) {
                return parameter.substring("state=".length());
            }
        }
        throw new AssertionError("Authorization URL has no state parameter");
    }

    @SuppressWarnings("unchecked")
    private ObjectProvider<BffTenantSwitchSecurityAuditIngress> auditIngressProvider() {
        return org.mockito.Mockito.mock(ObjectProvider.class);
    }
}
