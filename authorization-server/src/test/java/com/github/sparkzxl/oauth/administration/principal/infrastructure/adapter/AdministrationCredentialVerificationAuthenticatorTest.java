package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.iam.server.authentication.CredentialVerificationRequest;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationResult;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.oauth.application.port.CredentialAttemptProtectionPort;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 管理凭证VerificationAuthenticator测试。
 *
 * @author zhouxinlei
 * @since 2026-08-24
 */
@ExtendWith(MockitoExtension.class)
class AdministrationCredentialVerificationAuthenticatorTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProtectionService userProtectionService;
    @Mock
    private CredentialAttemptProtectionPort attemptProtector;
    @Mock
    private CredentialAttemptProtectionPort.AttemptProtection protection;
    @Mock
    private LoginAuditApplicationService loginAuditApplicationService;

    private AdministrationCredentialVerificationAuthenticator authenticator;

    @BeforeEach
    void setUp() {
        authenticator = new AdministrationCredentialVerificationAuthenticator(userRepository, userProtectionService,
                attemptProtector, loginAuditApplicationService);
        when(attemptProtector.resolve("tenant-a", "master", "alice")).thenReturn(protection);
    }

    @Test
    void authenticatesAnActiveUserAndClearsTheApplicationFailureWindow() {
        when(userRepository.getCredentialVerificationSubject("tenant-a", "alice"))
                .thenReturn(user("tenant-a", "correct-password"));
        when(userProtectionService.maskedValues("tenant-a", 42L,
                Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE)))
                .thenReturn(protectedValues("a****@example.com", "138****8000"));

        CredentialVerificationResult result = authenticator.authenticate(request());

        assertTrue(result.isAuthenticated());
        assertEquals("42", result.identity().principal().subject());
        assertEquals("a****@example.com", result.identity().principal().email());
        verify(protection).recordSuccess();
        verify(protection, never()).recordFailure();
    }

    @Test
    void recordsARejectedCredentialInTheApplicationScopedFailureWindow() {
        when(userRepository.getCredentialVerificationSubject("tenant-a", "alice"))
                .thenReturn(user("tenant-a", "other-password"));

        CredentialVerificationResult result = authenticator.authenticate(request());

        assertFalse(result.isAuthenticated());
        assertEquals(CredentialVerificationResult.Reason.INVALID_PASSWORD, result.reason());
        verify(protection).recordFailure();
        verify(protection, never()).recordSuccess();
        verify(loginAuditApplicationService).recordPasswordFailure(42L, "tenant-a");
    }

    @Test
    void unknownUserIsAnExpectedFailureAndStillCountsTheCredentialFailure() {
        when(userRepository.getCredentialVerificationSubject("tenant-a", "alice")).thenReturn(null);

        CredentialVerificationResult result = authenticator.authenticate(request());

        assertFalse(result.isAuthenticated());
        assertEquals(CredentialVerificationResult.Reason.USER_NOT_FOUND, result.reason());
        verify(protection).recordFailure();
        verify(loginAuditApplicationService, never()).recordPasswordFailure(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void userRepositoryFailurePropagatesWithoutBeingConvertedToBadCredentials() {
        IllegalStateException failure = new IllegalStateException("user store unavailable");
        when(userRepository.getCredentialVerificationSubject("tenant-a", "alice")).thenThrow(failure);

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> authenticator.authenticate(request()));

        assertSame(failure, thrown);
        verify(protection, never()).recordFailure();
        verifyNoInteractions(loginAuditApplicationService);
    }

    @Test
    void distinguishesLockedDisabledAndCrossTenantUsers() {
        when(protection.isLocked()).thenReturn(false);
        when(attemptProtector.resolve("tenant-a", "master", "disabled")).thenReturn(protection);
        when(userRepository.getCredentialVerificationSubject("tenant-a", "disabled")).thenReturn(
                user("tenant-a", "correct-password").setStatus(false));
        when(userRepository.getCredentialVerificationSubject("tenant-a", "alice")).thenReturn(
                user("tenant-b", "correct-password"));

        CredentialVerificationResult disabled = authenticator.authenticate(request("disabled"));
        CredentialVerificationResult crossTenant = authenticator.authenticate(request("alice"));

        assertEquals(CredentialVerificationResult.Reason.ACCOUNT_DISABLED, disabled.reason());
        assertEquals(CredentialVerificationResult.Reason.TENANT_MISMATCH, crossTenant.reason());
    }

    @Test
    void disabledUserWithWrongPasswordCannotRevealAccountState() {
        when(userRepository.getCredentialVerificationSubject("tenant-a", "alice")).thenReturn(
                user("tenant-a", "correct-password").setStatus(false));

        CredentialVerificationResult result = authenticator.authenticate(
                request("alice", "wrong-password"));

        assertFalse(result.isAuthenticated());
        assertEquals(CredentialVerificationResult.Reason.INVALID_PASSWORD, result.reason());
        verify(protection).recordFailure();
        verify(loginAuditApplicationService).recordPasswordFailure(42L, "tenant-a");
    }

    @Test
    void lockedCredentialIdentifierReturnsLockedWithoutReadingOrVerifyingThePassword() {
        when(protection.isLocked()).thenReturn(true);
        when(protection.lockRemainingSeconds()).thenReturn(65L);

        CredentialVerificationResult result = authenticator.authenticate(request());

        assertFalse(result.isAuthenticated());
        assertEquals(CredentialVerificationResult.Reason.ACCOUNT_LOCKED, result.reason());
        assertEquals(65L, result.retryAfterSeconds());
        verify(userRepository, never()).getCredentialVerificationSubject(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
        verify(protection, never()).recordFailure();
        verify(protection, never()).recordSuccess();
    }

    @Test
    void lockedCredentialIdentifierReturnsTheSameTemporaryStateForAnyPassword() {
        when(protection.isLocked()).thenReturn(true);
        when(protection.lockRemainingSeconds()).thenReturn(65L);

        CredentialVerificationResult result = authenticator.authenticate(
                request("alice", "wrong-password"));

        assertFalse(result.isAuthenticated());
        assertEquals(CredentialVerificationResult.Reason.ACCOUNT_LOCKED, result.reason());
        assertEquals(65L, result.retryAfterSeconds());
        verify(userRepository, never()).getCredentialVerificationSubject(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
        verify(protection, never()).recordFailure();
        verify(loginAuditApplicationService, never()).recordPasswordFailure(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString());
    }

    /** 原密码验证后发生重置时，身份仍保留原读取的世代，不能靠再次取用户升级。 */
    @Test
    void resetDuringProjectionCannotPromoteTheOriginalPasswordProof() {
        java.util.concurrent.atomic.AtomicLong current = new java.util.concurrent.atomic.AtomicLong(51L);
        User original = user("tenant-a", "correct-password").setCredentialGeneration(51L).setVersion(3);
        when(userRepository.getCredentialVerificationSubject("tenant-a", "alice")).thenReturn(original);
        when(userProtectionService.maskedValues("tenant-a", 42L,
                Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE))).thenAnswer(call -> {
                    current.incrementAndGet();
                    return protectedValues("a****@example.com", "138****8000");
                });
        CredentialVerificationResult result = authenticator.authenticate(request());
        assertTrue(result.isAuthenticated());
        assertEquals(Long.valueOf(51L), result.identity().credentialGeneration());
        com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator validator =
                new com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator((tenant, subject) -> current.get());
        assertFalse(validator.isCurrent(result.identity()));
        verify(userRepository, times(1)).getCredentialVerificationSubject("tenant-a", "alice");
        verifyNoMoreInteractions(userRepository);
    }

    private CredentialVerificationRequest request() {
        return request("alice");
    }

    private CredentialVerificationRequest request(String username) {
        return request(username, "correct-password");
    }

    private CredentialVerificationRequest request(String username, String password) {
        return new CredentialVerificationRequest(RegisteredClient.builder("master")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a")).build(),
                username, password);
    }

    private User user(String tenantId, String password) {
        return new User().setId(42L).setUsername("alice").setTenantId(tenantId).setUserCode("U-42")
                .setUserType("employee").setUserTypeName("员工").setEmail("adp:v1:email-ciphertext")
                .setPhoneNumber("adp:v1:phone-ciphertext").setStatus(Boolean.TRUE)
                .setPassword(PasswordUtils.encodePassword(password));
    }

    private static Map<String, String> protectedValues(String email, String phoneNumber) {
        Map<String, String> values = new HashMap<>();
        values.put(ProtectedFieldCode.USER_EMAIL, email);
        values.put(ProtectedFieldCode.USER_PHONE, phoneNumber);
        return values;
    }
}
