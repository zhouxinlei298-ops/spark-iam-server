package com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant;

import com.github.sparkzxl.iam.core.oauth2.ExtensionOAuth2Grant;
import com.github.sparkzxl.iam.core.token.TokenPair;
import com.github.sparkzxl.iam.server.assurance.AcrLevel;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.server.grant.AuthorizationGrantContext;
import com.github.sparkzxl.iam.server.grant.AuthorizationGrantFlowStart;
import com.github.sparkzxl.iam.server.token.InMemoryAuthorizationService;
import com.github.sparkzxl.iam.server.token.endpoint.TokenEndpointRequest;
import com.github.sparkzxl.iam.server.token.issuance.TokenIssuanceService;
import com.github.sparkzxl.iam.server.token.issuance.TokenIssuanceSupport;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.CaIdentityFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Extension授权CA授权许可处理器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class ExtensionAuthorizationCaGrantHandlerTest {

    private static final DateTimeFormatter CERTIFICATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Mock
    private CaIdentityFacade caIdentityFacade;
    @Mock
    private LoginAuditApplicationService loginAuditApplicationService;

    @Test
    void createsAFlowInputWithStrongCaAssuranceForTheRegisteredTenant() {
        when(caIdentityFacade.resolve(eq("tenant-a"), eq("91330100TEST"), eq("ukey-1"),
                any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(identity("tenant-a"));

        AuthorizationGrantFlowStart result = flow().start(context(
                request(LocalDateTime.now().minusMinutes(1), LocalDateTime.now().plusMinutes(1)),
                confidentialClient("tenant-a")));

        assertEquals("direct-grant", result.flowType());
        assertEquals("42", result.initialIdentity().principal().subject());
        assertEquals(Long.valueOf(51L), result.initialIdentity().credentialGeneration());
        assertEquals(AcrLevel.MFA_STRONG.urn(), result.initialIdentity().claims().get("acr"));
        assertTrue(((java.util.Collection<?>) result.initialIdentity().claims().get("amr")).contains("ca"));
        assertTrue(result.attributes().isEmpty());
        assertTrue(result.transientAttachments().isEmpty());
        verifyNoInteractions(loginAuditApplicationService);
    }

    @Test
    void rejectsExpiredCertificateWithoutResolvingTheIdentity() {
        AuthorizationServerException error = assertThrows(AuthorizationServerException.class, () -> flow().start(context(
                request(LocalDateTime.now().minusMinutes(2), LocalDateTime.now().minusMinutes(1)),
                confidentialClient("tenant-a"))));

        assertEquals("invalid_grant", error.code());
        verifyNoInteractions(caIdentityFacade, loginAuditApplicationService);
    }

    @Test
    void caIdentityFacadeFailurePropagatesInsteadOfBecomingInvalidGrant() {
        IllegalStateException failure = new IllegalStateException("certificate repository unavailable");
        when(caIdentityFacade.resolve(eq("tenant-a"), eq("91330100TEST"), eq("ukey-1"),
                any(LocalDateTime.class), any(LocalDateTime.class))).thenThrow(failure);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> flow().start(context(
                request(LocalDateTime.now().minusMinutes(1), LocalDateTime.now().plusMinutes(1)),
                confidentialClient("tenant-a"))));

        assertSame(failure, thrown);
        verifyNoInteractions(loginAuditApplicationService);
    }

    @Test
    void rejectsMfaOrInteractionParametersBecauseCaGrantDoesNotHaveAnInteractionResume() {
        java.util.LinkedHashMap<String, String> parameters = requestParameters(LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMinutes(1));
        parameters.put("mfa_code", "123456");
        TokenEndpointRequest request = TokenEndpointRequest.unauthenticated()
                .grant(ExtensionOAuth2Grant.EXTENSION_CA.grantType())
                .clientId("server-client")
                .clientSecret("secret")
                .scopes(Collections.emptySet())
                .additionalParameters(parameters)
                .build();

        AuthorizationServerException error = assertThrows(AuthorizationServerException.class,
                () -> flow().start(context(request, confidentialClient("tenant-a"))));

        assertEquals("invalid_grant", error.code());
        verifyNoInteractions(caIdentityFacade, loginAuditApplicationService);
    }

    private ExtensionAuthorizationCaGrantHandler flow() {
        return new ExtensionAuthorizationCaGrantHandler(caIdentityFacade, loginAuditApplicationService);
    }

    private TokenEndpointRequest request(LocalDateTime notBefore, LocalDateTime notAfter) {
        return TokenEndpointRequest.unauthenticated()
                .grant(ExtensionOAuth2Grant.EXTENSION_CA.grantType())
                .clientId("server-client")
                .clientSecret("secret")
                .scopes(Collections.emptySet())
                .additionalParameters(requestParameters(notBefore, notAfter))
                .build();
    }

    private LinkedHashMap<String, String> requestParameters(LocalDateTime notBefore, LocalDateTime notAfter) {
        LinkedHashMap<String, String> parameters = new LinkedHashMap<>();
        parameters.put("ca_subject", "91330100TEST");
        parameters.put("ca_issuer", "CN");
        parameters.put("ca_serial_number", "ukey-1");
        parameters.put("not_before", notBefore.format(CERTIFICATE_TIME_FORMATTER));
        parameters.put("not_after", notAfter.format(CERTIFICATE_TIME_FORMATTER));
        return parameters;
    }

    private AuthorizationGrantContext context(TokenEndpointRequest request, RegisteredClient client) {
        TokenIssuanceSupport support = TokenIssuanceSupport.builder((identity, tokenRequest) -> new TokenPair(
                        "access-token", null, "Bearer", Instant.now().plus(Duration.ofHours(1)), tokenRequest.scopes()))
                .authorizationService(new InMemoryAuthorizationService())
                .build();
        return new AuthorizationGrantContext(request, client, new TokenIssuanceService(support));
    }

    private RegisteredClient confidentialClient(String tenantId) {
        return RegisteredClient.builder("server-client")
                .clientSecretHash("hash")
                .clientAuthenticationMethod("client_secret_post")
                .attributes(Collections.singletonMap("tenant_id", tenantId))
                .build();
    }

    private AuthenticatedIdentitySnapshot identity(String tenantId) {
        return new AuthenticatedIdentitySnapshot(SubjectId.of("42"), TenantId.of(tenantId), "alice", "Alice",
                "Alice", "alice@example.com", null, null, null, null, null, null, null, null,
                Collections.emptyMap(), 51L);
    }
}
