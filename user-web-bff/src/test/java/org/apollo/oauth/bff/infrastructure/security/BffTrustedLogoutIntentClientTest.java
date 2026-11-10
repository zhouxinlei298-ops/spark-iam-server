package org.apollo.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.client.RestTemplate;

import javax.servlet.http.Cookie;
import java.net.URI;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * BFF 签发客户端契约：配置/SSO Cookie 前置、成功解析与失败回落。
  *
 * @author zhouxinlei
 * @since 2026-11-09
 */
class BffTrustedLogoutIntentClientTest {

    private static final String TOKEN = "0123456789abcdef0123456789abcdef";
    private static final URI END_SESSION = URI.create("https://issuer.example/oauth/logout?client_id=rp"
            + "&post_logout_redirect_uri=https%3A%2F%2Fbff.example%2Fcallback&state=state");

    private final BffProperties properties = new BffProperties();
    private final RestTemplate restTemplate = mock(RestTemplate.class);
    private final OidcClientRegistrationRepository registrations =
            mock(OidcClientRegistrationRepository.class);

    private BffTrustedLogoutIntentClient client() {
        return new BffTrustedLogoutIntentClient(properties, registrations, restTemplate);
    }

    private void stubRegistration() {
        OAuth2ClientRegistration oauth2 = OAuth2ClientRegistration.builder("master")
                .clientId("rp").clientSecret("secret")
                .issuer(URI.create("https://issuer.example"))
                .authorizationEndpoint(URI.create("https://issuer.example/oauth/authorize"))
                .tokenEndpoint(URI.create("https://issuer.example/oauth/token"))
                .redirectUri(URI.create("https://bff.example/callback"))
                .build();
        OidcClientRegistration registration = new OidcClientRegistration(oauth2,
                URI.create("https://issuer.example"), URI.create("https://issuer.example/jwks"),
                "RS256");
        when(registrations.findByRegistrationId("master")).thenReturn(Optional.of(registration));
    }

    private static MockHttpServletRequest requestWithCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("SPARK_IAM_SSO_LOCAL", "sso-cookie"));
        return request;
    }

    @Test
    void skipsWhenTokenOrCookieMissing() {
        MockHttpServletRequest noCookie = new MockHttpServletRequest();
        assertFalse(client().issue(noCookie, "master", "state", END_SESSION).isPresent());

        properties.setLogoutIntentServiceToken(TOKEN);
        assertFalse(client().issue(new MockHttpServletRequest(), "master", "state", END_SESSION)
                .isPresent());
    }

    @Test
    void returnsIntentIdOnSuccess() {
        properties.setLogoutIntentServiceToken(TOKEN);
        stubRegistration();
        Map<String, Object> body = new HashMap<>();
        body.put("intentId", "intent-1");
        when(restTemplate.exchange(any(URI.class), any(), any(), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(body, HttpStatus.OK));

        assertEquals(Optional.of("intent-1"),
                client().issue(requestWithCookie(), "master", "state", END_SESSION));
    }

    @Test
    void fallsBackOnFailure() {
        properties.setLogoutIntentServiceToken(TOKEN);
        stubRegistration();
        when(restTemplate.exchange(any(URI.class), any(), any(), eq(Map.class)))
                .thenThrow(new IllegalStateException("unavailable"));

        assertFalse(client().issue(requestWithCookie(), "master", "state", END_SESSION).isPresent());
    }
}
