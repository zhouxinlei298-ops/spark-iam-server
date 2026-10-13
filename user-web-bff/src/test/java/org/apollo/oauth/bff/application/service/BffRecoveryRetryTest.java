package org.apollo.oauth.bff.application.service;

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
import org.apollo.oauth.bff.infrastructure.security.BffProperties;
import org.apollo.oauth.bff.infrastructure.security.BffSessionStore;
import org.apollo.oauth.bff.infrastructure.security.BffTokenRevocation;
import org.apollo.oauth.bff.infrastructure.security.InMemoryBffSessionStore;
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
        when(registrationRepository.findByRegistrationId("apollo-user-web"))
                .thenReturn(Optional.of(registration()));
        OidcAuthorizationRequestService authorizationRequestService = new OidcAuthorizationRequestService(
                new OAuth2AuthorizationRequestFactory(sessionStore, new PkceGenerator()),
                new OAuth2AuthorizationUrlBuilder());
        return BffTestSupport.service(properties, sessionStore,
                BffTestSupport.cookieService(properties), registrationRepository,
                authorizationRequestService, new OAuth2AuthorizationUrlBuilder(), oidcCallbackService,
                evidenceStore, tokenClient, tokenRevocation, observabilityListenerProvider, null, null);
    }

    private static OidcClientRegistration registration() {
        OAuth2ClientRegistration oauth2 = OAuth2ClientRegistration.builder("apollo-user-web")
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

    private static BffProperties properties() {
        BffProperties properties = new BffProperties();
        properties.setEnabled(true);
        properties.setRegistrationId("apollo-user-web");
        properties.setStateTtl(Duration.ofMinutes(5));
        return properties;
    }
}
