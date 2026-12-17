package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.authentication.AuthenticationCommand;
import com.github.sparkzxl.iam.authentication.AuthenticationMethod;
import com.github.sparkzxl.iam.authentication.AuthenticationRequest;
import com.github.sparkzxl.iam.authentication.PasswordAuthenticationProof;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationAuthenticator;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationResult;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import java.time.Instant;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationLoginRestrictionQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 密码交互认证处理器必须稳定区分已验证账号的停用状态与普通凭据失败。
 */
@ExtendWith(MockitoExtension.class)
class ApolloPasswordAuthenticationMethodHandlerTest {

    @Mock
    private CredentialVerificationAuthenticator authenticator;
    @Mock
    private RegisteredClientRepository clientRepository;
    @Mock
    private ApplicationLoginRestrictionQuery loginRestrictionQuery;

    private ApolloPasswordAuthenticationMethodHandler handler;

    @BeforeEach
    void setUp() {
        handler = new ApolloPasswordAuthenticationMethodHandler(authenticator, clientRepository,
                loginRestrictionQuery);
        lenient().when(clientRepository.findByClientId("master"))
                .thenReturn(RegisteredClient.builder("master").build());
    }

    @Test
    void verifiedDisabledAccountReturnsStableAccountStateCode() {
        when(authenticator.authenticate(any())).thenReturn(CredentialVerificationResult.failed(
                CredentialVerificationResult.Reason.ACCOUNT_DISABLED));

        IamException failure = assertThrows(IamException.class, () -> handler.authenticate(request()));

        assertEquals(OAuth2ErrorCodes.ACCOUNT_DISABLED, failure.code());
    }

    @Test
    void wrongPasswordReturnsGenericCredentialFailure() {
        when(authenticator.authenticate(any())).thenReturn(CredentialVerificationResult.failed(
                CredentialVerificationResult.Reason.INVALID_PASSWORD));

        IamException failure = assertThrows(IamException.class, () -> handler.authenticate(request()));

        assertEquals(OAuth2ErrorCodes.INVALID_CREDENTIALS, failure.code());
    }

    @Test
    void lockedAccountReturnsStableTemporaryStateCode() {
        when(authenticator.authenticate(any())).thenReturn(CredentialVerificationResult.failed(
                CredentialVerificationResult.Reason.ACCOUNT_LOCKED));

        IamException failure = assertThrows(IamException.class, () -> handler.authenticate(request()));

        assertEquals(OAuth2ErrorCodes.ACCOUNT_LOCKED, failure.code());
    }

    @Test
    void lockedAccountWithVerifiedPasswordReceivesCoarseRelativeRetryTime() {
        when(authenticator.authenticate(any())).thenReturn(CredentialVerificationResult.failed(
                CredentialVerificationResult.Reason.ACCOUNT_LOCKED, 65L));

        AuthorizationServerException failure = assertThrows(AuthorizationServerException.class,
                () -> handler.authenticate(request()));

        assertEquals(OAuth2ErrorCodes.ACCOUNT_LOCKED, failure.code());
        assertEquals("登录尝试次数过多，为保护账号已临时限制登录，请约 2 分钟后重试。", failure.getMessage());
        assertTrue(failure.isDescriptionPublic());
    }

    @Test
    void unknownUserReturnsTheSameGenericCredentialFailure() {
        when(authenticator.authenticate(any())).thenReturn(CredentialVerificationResult.failed(
                CredentialVerificationResult.Reason.USER_NOT_FOUND));

        IamException failure = assertThrows(IamException.class, () -> handler.authenticate(request()));

        assertEquals(OAuth2ErrorCodes.INVALID_CREDENTIALS, failure.code());
    }

    @Test
    void nonCompletionCommandReturnsStableInvalidRequest() {
        AuthenticationRequest request = new AuthenticationRequest("tenant-a", "master", "interaction-1",
                AuthenticationCommand.begin(AuthenticationMethod.PASSWORD), Instant.now());

        IamException failure = assertThrows(IamException.class, () -> handler.authenticate(request));

        assertEquals(OAuth2ErrorCodes.INVALID_REQUEST, failure.code());
    }

    @Test
    void restrictedLoginIsDeniedAfterPasswordProofSucceeds() {
        when(authenticator.authenticate(any())).thenReturn(
                CredentialVerificationResult.authenticated(identity()));
        when(loginRestrictionQuery.isLoginAllowed("tenant-a", "master", "alice")).thenReturn(false);

        IamException failure = assertThrows(IamException.class, () -> handler.authenticate(request()));

        assertEquals(OAuth2ErrorCodes.ACCESS_DENIED, failure.code());
        verify(loginRestrictionQuery).isLoginAllowed("tenant-a", "master", "alice");
    }

    @Test
    void allowedUserCompletesPasswordAuthentication() {
        when(authenticator.authenticate(any())).thenReturn(
                CredentialVerificationResult.authenticated(identity()));
        when(loginRestrictionQuery.isLoginAllowed("tenant-a", "master", "alice")).thenReturn(true);

        assertEquals("alice", handler.authenticate(request()).identity().principal().username());
    }

    private AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(new IdentityPrincipal("42", "alice", "Alice", null, "tenant-a",
                Collections.emptyMap()), Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }

    private AuthenticationRequest request() {
        PasswordAuthenticationProof proof = new PasswordAuthenticationProof("alice",
                "wrong-password".toCharArray());
        return new AuthenticationRequest("tenant-a", "master", "interaction-1",
                AuthenticationCommand.complete(AuthenticationMethod.PASSWORD, proof), Instant.now());
    }
}
