package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.oauth2.client.OAuth2Utils;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import java.net.URI;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Rest模板BFF令牌Revocation测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@ExtendWith(MockitoExtension.class)
class RestTemplateBffTokenRevocationTest {

    private static final String REGISTRATION_ID = "master";

    @Mock
    private OidcClientRegistrationRepository registrationRepository;

    private MockRestServiceServer server;
    private RestTemplateBffTokenRevocation tokenRevocation;

    @BeforeEach
    void setUp() {
        RestTemplate restTemplate = new RestTemplate();
        server = MockRestServiceServer.bindTo(restTemplate).build();
        tokenRevocation = new RestTemplateBffTokenRevocation(restTemplate, registrationRepository, REGISTRATION_ID);
    }

    @Test
    void revokesTokensWithClientSecretPostAuthentication() {
        OAuth2ClientRegistration registration = registration("client_secret_post");
        when(registrationRepository.findByRegistrationId(REGISTRATION_ID))
                .thenReturn(Optional.of(oidcRegistration(registration)));
        server.expect(once(), requestTo("https://issuer.example.test/oauth/revoke"))
                .andExpect(method(POST))
                .andExpect(header("Content-Type", containsString(MediaType.APPLICATION_FORM_URLENCODED_VALUE)))
                .andExpect(content().string(containsString("token=refresh-token")))
                .andExpect(content().string(containsString("token_type_hint=refresh_token")))
                .andExpect(content().string(containsString("client_id=bff-client")))
                .andExpect(content().string(containsString("client_secret=secret")))
                .andRespond(withSuccess());

        tokenRevocation.revoke("refresh-token", BffTokenRevocation.HINT_REFRESH_TOKEN, "bff-client");

        server.verify();
    }

    @Test
    void revokesTokensWithClientSecretBasicAuthentication() {
        OAuth2ClientRegistration registration = registration("client_secret_basic");
        when(registrationRepository.findByRegistrationId(REGISTRATION_ID))
                .thenReturn(Optional.of(oidcRegistration(registration)));
        server.expect(once(), requestTo("https://issuer.example.test/oauth/revoke"))
                .andExpect(method(POST))
                .andExpect(header("Authorization", OAuth2Utils.basicAuthorization("bff-client", "secret")))
                .andExpect(content().string(containsString("token=access-token")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("client_secret"))))
                .andRespond(withSuccess());

        tokenRevocation.revoke("access-token", BffTokenRevocation.HINT_ACCESS_TOKEN, "bff-client");

        server.verify();
    }

    private OAuth2ClientRegistration registration(String authenticationMethod) {
        return OAuth2ClientRegistration.builder(REGISTRATION_ID)
                .clientId("bff-client")
                .clientSecret("secret")
                .tokenEndpoint(URI.create("https://issuer.example.test/oauth/token"))
                .revocationEndpoint(URI.create("https://issuer.example.test/oauth/revoke"))
                .clientAuthenticationMethod(authenticationMethod)
                .build();
    }

    private OidcClientRegistration oidcRegistration(OAuth2ClientRegistration registration) {
        return new OidcClientRegistration(registration, URI.create("https://issuer.example.test"),
                URI.create("https://issuer.example.test/oauth/jwks"), "RS256");
    }
}
