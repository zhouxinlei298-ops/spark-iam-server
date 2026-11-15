package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.token.TokenPair;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.oidc.idtoken.IdTokenClaimsBuilder;
import com.github.sparkzxl.iam.server.oidc.idtoken.IdTokenSigner;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.AuthorizationTokenType;
import com.github.sparkzxl.iam.server.token.InMemoryAuthorizationService;
import com.github.sparkzxl.iam.server.token.endpoint.TokenEndpointResponse;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ApolloExtensionOAuth2Grant;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Apollo令牌Issuer服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-10
 */
@ExtendWith(MockitoExtension.class)
class ApolloTokenIssuerServiceTest {

    private static final OAuth2Grant THIRD_LOGIN_GRANT = ApolloExtensionOAuth2Grant.EXTENSION_THIRD_LOGIN.grantType();

    @Mock
    private RegisteredClientRepository registeredClientRepository;
    @Mock
    private ApolloUserDetailsService userDetailsService;

    private AuthorizationService authorizationService;
    private ApolloTokenIssuerService service;

    @BeforeEach
    void setUp() {
        authorizationService = new InMemoryAuthorizationService();
        service = new ApolloTokenIssuerService(registeredClientRepository,
                (identity, request) -> new TokenPair("access-token", null, "Bearer",
                        Instant.now().plusSeconds(300), request.scopes()),
                null, null, userDetailsService, authorizationService);
    }

    @Test
    void issuesSocialTokenThroughTheUnifiedIssuanceServiceAndPersistsTrustedEvidence() {
        AuthenticatedIdentity identity = identity();
        when(registeredClientRepository.findByClientId("social-client"))
                .thenReturn(client(THIRD_LOGIN_GRANT));
        when(userDetailsService.loadBySubject("42")).thenReturn(identity);

        TokenEndpointResponse response = service.issueToken("social-client", "42", THIRD_LOGIN_GRANT,
                "social client is unavailable");

        assertEquals("access-token", response.accessToken());
        Authorization authorization = authorizationService.findByToken("access-token", AuthorizationTokenType.ACCESS_TOKEN)
                .orElseThrow(AssertionError::new);
        assertEquals("42", authorization.authenticationEvidence().subject());
        assertEquals(identity.authenticatedAt(), authorization.authenticationEvidence().authenticatedAt());
        assertEquals("42", authorization.identity().principal().subject());
    }

    @Test
    void rejectsAClientThatIsNotRegisteredForTheRequestedSocialGrant() {
        when(registeredClientRepository.findByClientId("social-client"))
                .thenReturn(client(OAuth2Grant.CLIENT_CREDENTIALS));

        IamException exception = assertThrows(IamException.class,
                () -> service.issueToken("social-client", "42", THIRD_LOGIN_GRANT,
                        "social client is unavailable"));

        assertEquals("unauthorized_client", exception.code());
        verify(userDetailsService, never()).loadBySubject("42");
        assertFalse(authorizationService.findByToken("access-token", AuthorizationTokenType.ACCESS_TOKEN).isPresent());
    }

    private RegisteredClient client(OAuth2Grant grant) {
        return RegisteredClient.builder("social-client")
                .clientSecretHash("secret-hash")
                .clientAuthenticationMethod("client_secret_post")
                .grantTypes(new java.util.LinkedHashSet<OAuth2Grant>(java.util.Arrays.asList(
                        grant, OAuth2Grant.REFRESH_TOKEN)))
                .scopes(Collections.singleton("profile"))
                .build();
    }

    private AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(new IdentityPrincipal("42", "social-user", "Social User", null,
                "tenant-a", Collections.emptyMap()), Collections.singleton("profile"), Instant.now(),
                Collections.emptyMap());
    }
}
