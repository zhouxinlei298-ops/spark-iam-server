package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.oauth2.client.authorization.InMemoryOAuth2AuthorizationSessionStore;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationRequestFactory;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationUrlBuilder;
import com.github.sparkzxl.iam.oauth2.client.authorization.PkceGenerator;
import com.github.sparkzxl.iam.oauth2.client.error.OAuth2ClientError;
import com.github.sparkzxl.iam.oauth2.client.error.OAuth2ClientException;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidenceStore;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenClient;
import com.github.sparkzxl.iam.oidc.client.OidcAuthorizationRequestService;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import java.net.URI;
import java.time.Duration;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffTokenRevocation;
import com.github.sparkzxl.oauth.bff.infrastructure.security.InMemoryBffSessionStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * BFF 回调对可恢复失败的有限重试测试（ADR-0004 D4、计划 §5.5.1 / §11.3）。
 *
 * <p>断言：可恢复超时（标准码 {@code temporarily_unavailable} + 一次性 {@code recovery_token}）最多
 * 自动重启一次，预算随新 attempt 延续，超预算走受控失败页且不进入循环。</p>
 */
@ExtendWith(MockitoExtension.class)
class BffRecoveryRetryTest {

    private static final String RETURN_PATH = "/admin/applications";
    private static final String STATE = "state-1";
    private static final String RECOVERY_TOKEN = "recovery-token-1";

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

    @Test
    void recoverableTimeoutRestartsOnceWithRecoveryTokenAndCarriesBudget() {
        BffService service = service();
        sessionStore.saveReturnTo(STATE, RETURN_PATH, properties.getStateTtl());
        when(oidcCallbackService.complete(any())).thenThrow(temporarilyUnavailable());

        ResponseEntity<Void> response = service.callback(null, STATE, "temporarily_unavailable", "expired",
                recoveryRequest(), new MockHttpServletResponse());

        assertEquals(303, response.getStatusCodeValue());
        String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
        assertNotNull(location);
        assertTrue(location.contains("recovery_token=" + RECOVERY_TOKEN), location);
        assertFalse(location.contains("/403"), "可恢复失败不得直接进入受控失败页");
        String newState = stateOf(location);
        assertTrue(sessionStore.isRecoveryAttempt(newState), "新 attempt 必须继承已用预算");
        assertEquals(Optional.of(RETURN_PATH), sessionStore.consumeReturnTo(newState),
                "重启必须保留安全 return path");
    }

    @Test
    void recoverableTimeoutDeliversRecoveryTokenThroughParWhenConfigured() {
        com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParClient parClient =
                org.mockito.Mockito.mock(com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParClient.class);
        org.mockito.Mockito.when(parClient.push(any())).thenReturn(
                new com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParResponse(
                        "urn:ietf:params:oauth:request_uri:recovery-1", 60L));
        BffService service = service(parClient, parRegistration());
        sessionStore.saveReturnTo(STATE, RETURN_PATH, properties.getStateTtl());
        when(oidcCallbackService.complete(any())).thenThrow(temporarilyUnavailable());
        org.mockito.ArgumentCaptor<com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParRequest> captured =
                org.mockito.ArgumentCaptor.forClass(
                        com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParRequest.class);

        ResponseEntity<Void> response = service.callback(null, STATE, "temporarily_unavailable", "expired",
                recoveryRequest(), new MockHttpServletResponse());

        org.mockito.Mockito.verify(parClient).push(captured.capture());
        // recovery_token 只能作为 PAR 请求参数提交，不得出现在浏览器跳转地址里。
        assertEquals(RECOVERY_TOKEN,
                captured.getValue().authorizationParameters().get("recovery_token"));
        assertEquals("code", captured.getValue().authorizationParameters().get("response_type"));
        assertNotNull(captured.getValue().authorizationParameters().get("state"));
        assertNotNull(captured.getValue().authorizationParameters().get("nonce"));
        assertEquals("S256",
                captured.getValue().authorizationParameters().get("code_challenge_method"));

        String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
        assertNotNull(location);
        assertTrue(location.startsWith("https://issuer.example.test/oauth/authorize?client_id=bff-client"),
                location);
        assertTrue(location.contains("request_uri=urn%3Aietf%3Aparams%3Aoauth%3Arequest_uri%3Arecovery-1"),
                location);
        assertFalse(location.contains("recovery_token"), location);
        assertFalse(location.contains("state="), location);
        assertFalse(location.contains("nonce="), location);
        assertFalse(location.contains("code_challenge="), location);
        assertTrue(sessionStore.isRecoveryAttempt(
                        captured.getValue().authorizationParameters().get("state")),
                "PAR 模式同样要继承已用预算");
    }

    @Test
    void secondFailureDoesNotRestartAgain() {
        BffService service = service();
        sessionStore.saveReturnTo(STATE, RETURN_PATH, properties.getStateTtl());
        // 该 attempt 已是"重启后的第二次尝试"：预算已用，不得再次自动重启。
        sessionStore.saveRecoveryAttempt(STATE, properties.getStateTtl());
        when(oidcCallbackService.complete(any())).thenThrow(temporarilyUnavailable());

        ResponseEntity<Void> response = service.callback(null, STATE, "temporarily_unavailable", "expired",
                recoveryRequest(), new MockHttpServletResponse());

        assertEquals(303, response.getStatusCodeValue());
        String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
        assertNotNull(location);
        assertTrue(location.contains("/403"), "超预算必须跳受控页面，不进入循环");
        assertFalse(location.contains("recovery_token"), location);
    }

    @Test
    void timeoutWithoutRecoveryTokenIsNotRetried() {
        BffService service = service();
        when(oidcCallbackService.complete(any())).thenThrow(temporarilyUnavailable());

        // 落点解析失败等配置类 temporarily_unavailable 不携带 recovery_token：不得进入自动恢复。
        ResponseEntity<Void> response = service.callback(null, STATE, "temporarily_unavailable", "landing",
                new MockHttpServletRequest(), new MockHttpServletResponse());

        String location = response.getHeaders().getFirst(HttpHeaders.LOCATION);
        assertNotNull(location);
        assertTrue(location.contains("/403"), location);
    }

    @Test
    void recoveryRetainsPromptLoginAndRegeneratesProtocolMaterial() {
        assertRecoveryRetainsPromptAndRegeneratesProtocolMaterial("login");
    }

    @Test
    void recoveryRetainsPromptConsentAndRegeneratesProtocolMaterial() {
        assertRecoveryRetainsPromptAndRegeneratesProtocolMaterial("consent");
    }

    @Test
    void recoveryRetainsStandardSsoAndRegeneratesProtocolMaterial() {
        assertRecoveryRetainsPromptAndRegeneratesProtocolMaterial(null);
    }

    private void assertRecoveryRetainsPromptAndRegeneratesProtocolMaterial(String prompt) {
        com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParClient parClient =
                org.mockito.Mockito.mock(com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParClient.class);
        when(parClient.push(any())).thenReturn(
                new com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParResponse(
                        "urn:ietf:params:oauth:request_uri:test", 60L));
        BffService service = service(parClient, parRegistration());
        service.login(RETURN_PATH, prompt);
        org.mockito.ArgumentCaptor<com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParRequest> captured =
                org.mockito.ArgumentCaptor.forClass(
                        com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParRequest.class);
        org.mockito.Mockito.verify(parClient).push(captured.capture());
        java.util.Map<String, String> original = captured.getValue().authorizationParameters();
        when(oidcCallbackService.complete(any())).thenThrow(temporarilyUnavailable());

        service.callback(null, original.get("state"), "temporarily_unavailable", "expired",
                recoveryRequest(), new MockHttpServletResponse());

        org.mockito.Mockito.verify(parClient, org.mockito.Mockito.times(2)).push(captured.capture());
        java.util.Map<String, String> retried = captured.getValue().authorizationParameters();
        assertEquals(prompt, retried.get("prompt"));
        org.junit.jupiter.api.Assertions.assertNotEquals(original.get("state"), retried.get("state"));
        org.junit.jupiter.api.Assertions.assertNotEquals(original.get("nonce"), retried.get("nonce"));
        org.junit.jupiter.api.Assertions.assertNotEquals(
                original.get("code_challenge"), retried.get("code_challenge"));
        assertEquals(RECOVERY_TOKEN, retried.get("recovery_token"));
        assertEquals(prompt, sessionStore.consumeLoginContext(retried.get("state")).get().prompt());
    }

    @Test
    void missingTrustedLoginContextStopsRecovery() {
        BffService service = service();
        when(oidcCallbackService.complete(any())).thenThrow(temporarilyUnavailable());
        ResponseEntity<Void> response = service.callback(null, STATE, "temporarily_unavailable", "expired",
                recoveryRequest(), new MockHttpServletResponse());
        assertTrue(response.getHeaders().getFirst(HttpHeaders.LOCATION).contains("/403"));
    }

    private static MockHttpServletRequest recoveryRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("recovery_token", RECOVERY_TOKEN);
        return request;
    }

    private static OAuth2ClientException temporarilyUnavailable() {
        return new OAuth2ClientException(new OAuth2ClientError("temporarily_unavailable",
                "interaction expired", null));
    }

    private static String stateOf(String location) {
        int start = location.indexOf("state=");
        assertTrue(start >= 0, location);
        int end = location.indexOf('&', start);
        String value = end < 0 ? location.substring(start + "state=".length())
                : location.substring(start + "state=".length(), end);
        return value;
    }

    private BffService service() {
        return service(null);
    }

    private BffService service(com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParClient parClient) {
        return service(parClient, registration());
    }

    private BffService service(com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParClient parClient,
                               OidcClientRegistration registration) {
        when(registrationRepository.findByRegistrationId("spark-user-web"))
                .thenReturn(Optional.of(registration));
        OidcAuthorizationRequestService authorizationRequestService = new OidcAuthorizationRequestService(
                new OAuth2AuthorizationRequestFactory(sessionStore, new PkceGenerator()),
                new OAuth2AuthorizationUrlBuilder());
        return BffTestSupport.service(properties, sessionStore,
                BffTestSupport.cookieService(properties), registrationRepository,
                authorizationRequestService, new OAuth2AuthorizationUrlBuilder(), parClient,
                oidcCallbackService, evidenceStore, tokenClient, tokenRevocation,
                observabilityListenerProvider, null, null);
    }

    private static OidcClientRegistration registration() {
        OAuth2ClientRegistration oauth2 = OAuth2ClientRegistration.builder("spark-user-web")
                .clientId("bff-client")
                .clientSecret("secret")
                .authorizationEndpoint(URI.create("https://issuer.example.test/oauth/authorize"))
                .tokenEndpoint(URI.create("https://issuer.example.test/oauth/token"))
                .redirectUri(URI.create("https://console.example.com/api/bff/callback"))
                .clientAuthenticationMethod("client_secret_post")
                .defaultScopes(Collections.singleton("openid"))
                .build();
        return new OidcClientRegistration(oauth2, URI.create("https://issuer.example.test"),
                URI.create("https://issuer.example.test/oauth/jwks"), "RS256");
    }

    /**
     * 已配置 PAR 端点的注册：授权参数改由 PAR 提交，浏览器只带 client_id + request_uri。
     *
     * @return OIDC 注册
     */
    private static OidcClientRegistration parRegistration() {
        OAuth2ClientRegistration oauth2 = OAuth2ClientRegistration.builder("spark-user-web")
                .clientId("bff-client")
                .clientSecret("secret")
                .authorizationEndpoint(URI.create("https://issuer.example.test/oauth/authorize"))
                .tokenEndpoint(URI.create("https://issuer.example.test/oauth/token"))
                .parEndpoint(URI.create("https://issuer.example.test/oauth/par"))
                .redirectUri(URI.create("https://console.example.com/api/bff/callback"))
                .clientAuthenticationMethod("client_secret_post")
                .defaultScopes(Collections.singleton("openid"))
                .build();
        return new OidcClientRegistration(oauth2, URI.create("https://issuer.example.test"),
                URI.create("https://issuer.example.test/oauth/jwks"), "RS256");
    }

    private static BffProperties properties() {
        BffProperties properties = new BffProperties();
        properties.setEnabled(true);
        properties.setRegistrationId("spark-user-web");
        properties.setStateTtl(Duration.ofMinutes(5));
        return properties;
    }
}
