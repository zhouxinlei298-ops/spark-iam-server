package com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant;

import com.github.sparkzxl.iam.authentication.OtpVerificationProof;
import com.github.sparkzxl.iam.authentication.VerificationCommand;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.core.oauth2.ExtensionOAuth2Grant;
import com.github.sparkzxl.iam.core.token.TokenPair;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationAuthenticator;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationRequest;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationResult;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.server.grant.AuthorizationGrantContext;
import com.github.sparkzxl.iam.server.grant.AuthorizationGrantFlowResume;
import com.github.sparkzxl.iam.server.grant.AuthorizationGrantFlowStart;
import com.github.sparkzxl.iam.server.token.InMemoryAuthorizationService;
import com.github.sparkzxl.iam.server.token.endpoint.TokenEndpointRequest;
import com.github.sparkzxl.iam.server.token.endpoint.TokenIssuanceResult;
import com.github.sparkzxl.iam.server.token.issuance.TokenIssuanceService;
import com.github.sparkzxl.iam.server.token.issuance.TokenIssuanceSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 密码扩展授权的 Token Grant Flow 输入测试。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-24 10:20:00
 */
@ExtendWith(MockitoExtension.class)
class ExtensionAuthorizationPasswordGrantHandlerTest {

    @Mock
    private LoginAuditApplicationService loginAuditApplicationService;
    @Mock
    private CredentialVerificationAuthenticator credentialVerificationAuthenticator;

    @Test
    void authenticatesPasswordBeforeCreatingDirectGrantInput() {
        when(credentialVerificationAuthenticator.authenticate(any())).thenReturn(
                CredentialVerificationResult.authenticated(identity("tenant-a")));

        AuthorizationGrantFlowStart start = handler().start(context(request(Collections.emptyMap())));

        assertEquals("direct-grant", start.flowType());
        assertTrue(start.attributes().isEmpty());
        assertEquals("42", start.initialIdentity().principal().subject());
        assertTrue(start.transientAttachments().isEmpty());

        ArgumentCaptor<CredentialVerificationRequest> requestCaptor =
                ArgumentCaptor.forClass(CredentialVerificationRequest.class);
        verify(credentialVerificationAuthenticator).authenticate(requestCaptor.capture());
        assertEquals("alice", requestCaptor.getValue().username());
        assertEquals("server-client", requestCaptor.getValue().client().clientId());
        verifyNoInteractions(loginAuditApplicationService);
    }

    @Test
    void rejectsInvalidPasswordWithASafePublicAuthenticationDescription() {
        when(credentialVerificationAuthenticator.authenticate(any())).thenReturn(
                CredentialVerificationResult.failed(CredentialVerificationResult.Reason.INVALID_PASSWORD));

        AuthorizationServerException error = assertThrows(AuthorizationServerException.class,
                () -> handler().start(context(request(Collections.emptyMap()))));

        assertEquals("invalid_grant", error.code());
        assertNull(error.getMessage());
        assertTrue(error.isDescriptionPublic());
        verify(credentialVerificationAuthenticator).authenticate(any());
        verifyNoInteractions(loginAuditApplicationService);
    }

    @Test
    void rejectsLockedAccountWithASafePublicAuthenticationDescription() {
        when(credentialVerificationAuthenticator.authenticate(any())).thenReturn(
                CredentialVerificationResult.failed(CredentialVerificationResult.Reason.ACCOUNT_LOCKED));

        AuthorizationServerException error = assertThrows(AuthorizationServerException.class,
                () -> handler().start(context(request(Collections.emptyMap()))));

        assertEquals("invalid_grant", error.code());
        assertNull(error.getMessage());
        assertTrue(error.isDescriptionPublic());
        verify(credentialVerificationAuthenticator).authenticate(any());
        verifyNoInteractions(loginAuditApplicationService);
    }

    @Test
    void rejectsMissingCredentialVerificationResultAsServerError() {
        when(credentialVerificationAuthenticator.authenticate(any())).thenReturn(null);

        AuthorizationServerException error = assertThrows(AuthorizationServerException.class,
                () -> handler().start(context(request(Collections.emptyMap()))));

        assertEquals("server_error", error.code());
        assertEquals("凭证校验器未返回结果", error.getMessage());
        assertFalse(error.isDescriptionPublic());
        verifyNoInteractions(loginAuditApplicationService);
    }

    @Test
    void credentialVerifierInfrastructureFailurePropagatesToTheTokenBoundary() {
        IllegalStateException failure = new IllegalStateException("identity store unavailable");
        when(credentialVerificationAuthenticator.authenticate(any())).thenThrow(failure);

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> handler().start(context(request(Collections.emptyMap()))));

        assertSame(failure, thrown);
        verifyNoInteractions(loginAuditApplicationService);
    }

    @Test
    void rejectsUntrustedTenantBeforeCreatingFlowInput() {
        AuthorizationServerException error = assertThrows(AuthorizationServerException.class,
                () -> handler().start(context(request(Collections.emptyMap()), client(null))));

        assertEquals("invalid_grant", error.code());
        verifyNoInteractions(credentialVerificationAuthenticator, loginAuditApplicationService);
    }

    @Test
    void createsWhitelistedResumeInput() {
        TokenEndpointRequest request = resumeRequest("reference-1", "TOTP", "123456");

        AuthorizationGrantFlowResume resume = handler().resume(context(request));

        assertEquals("reference-1", resume.interactionReference());
        VerificationCommand.Complete command = assertInstanceOf(VerificationCommand.Complete.class,
                resume.input().get(FlowContext.KEY_VERIFICATION_COMMAND));
        assertEquals(VerificationMethod.TOTP, command.method());
        assertEquals("123456", assertInstanceOf(OtpVerificationProof.class, command.proof()).value());
        assertEquals("", request.additionalParameters().get("verification_code"));
    }

    @Test
    void rejectsIncompleteResumeInputBeforeTheTopLevelOrchestratorReadsTheSession() {
        AuthorizationServerException error = assertThrows(AuthorizationServerException.class,
                () -> handler().resume(context(resumeRequest("reference-1", "TOTP", null))));

        assertEquals("invalid_request", error.code());
        verifyNoInteractions(loginAuditApplicationService);
    }

    @Test
    void completesTokenIssuanceOnlyForAnIdentityInTheClientTenant() {
        TokenIssuanceResult result = handler().complete(context(request(Collections.emptyMap())),
                identity("tenant-a"), Collections.singleton("profile"));

        assertTrue(result.isTokenIssued());
        assertEquals("access-token", result.tokenResponse().accessToken());
        assertEquals(Collections.singleton("profile"), result.tokenResponse().scopes());
        verify(loginAuditApplicationService).recordPasswordGrantSuccess(42L, "tenant-a");
    }

    @Test
    void rejectsCrossTenantIdentityWithoutIssuingOrPublishing() {
        AuthorizationServerException error = assertThrows(AuthorizationServerException.class,
                () -> handler().complete(context(request(Collections.emptyMap())), identity("tenant-b"),
                        Collections.singleton("profile")));

        assertEquals("invalid_grant", error.code());
        verify(loginAuditApplicationService, never()).recordPasswordGrantSuccess(any(), any());
    }

    private ExtensionAuthorizationPasswordGrantHandler handler() {
        return new ExtensionAuthorizationPasswordGrantHandler(credentialVerificationAuthenticator, loginAuditApplicationService,
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloFlowResumePolicyGuard(
                        new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService(
                                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties(),
                                request -> com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision.allow())),
                new VerificationMethodResolver(new VerificationMethodRegistry(Collections.emptyList())));
    }

    private TokenEndpointRequest request(java.util.Map<String, String> parameters) {
        return TokenEndpointRequest.unauthenticated()
                .grant(ExtensionOAuth2Grant.EXTENSION_PASSWORD.grantType())
                .clientId("server-client")
                .clientSecret("secret")
                .username("alice")
                .password("password")
                .scopes(Collections.emptySet())
                .additionalParameters(parameters)
                .build();
    }

    private TokenEndpointRequest resumeRequest(String reference, String verificationMethod, String verificationCode) {
        LinkedHashMap<String, String> parameters = parameter("interaction_reference", reference);
        if (verificationMethod != null) {
            parameters.put("verification_method", verificationMethod);
        }
        if (verificationCode != null) {
            parameters.put("verification_code", verificationCode);
        }
        return TokenEndpointRequest.unauthenticated()
                .grant(ExtensionAuthorizationPasswordGrantHandler.GRANT)
                .clientId("server-client")
                .clientSecret("secret")
                .scopes(Collections.emptySet())
                .additionalParameters(parameters)
                .build();
    }

    private AuthorizationGrantContext context(TokenEndpointRequest request) {
        return context(request, client("tenant-a"));
    }

    private AuthorizationGrantContext context(TokenEndpointRequest request, RegisteredClient client) {
        TokenIssuanceSupport support = TokenIssuanceSupport.builder((identity, tokenRequest) -> new TokenPair(
                        "access-token", null, "Bearer", Instant.now().plus(Duration.ofHours(1)), tokenRequest.scopes()))
                .authorizationService(new InMemoryAuthorizationService())
                .build();
        return new AuthorizationGrantContext(request, client, new TokenIssuanceService(support));
    }

    private RegisteredClient client(String tenantId) {
        return RegisteredClient.builder("server-client")
                .clientSecretHash("hash")
                .clientAuthenticationMethod("client_secret_basic")
                .authorizationGrants(Collections.singleton(ExtensionAuthorizationPasswordGrantHandler.GRANT))
                .attributes(tenantId == null ? Collections.emptyMap()
                        : Collections.singletonMap("tenant_id", tenantId))
                .build();
    }

    private AuthenticatedIdentity identity(String tenantId) {
        return new AuthenticatedIdentity(new IdentityPrincipal("42", "alice", "Alice", null, tenantId,
                Collections.emptyMap()), Collections.emptySet(), Instant.now(),
                Collections.emptyMap());
    }

    private LinkedHashMap<String, String> parameter(String key, String value) {
        LinkedHashMap<String, String> parameters = new LinkedHashMap<>();
        parameters.put(key, value);
        return parameters;
    }

}
