package org.apollo.oauth.administration.identity.infrastructure.adapter;

import com.github.sparkzxl.iam.server.authentication.CredentialVerificationRequest;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationResult;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.apollo.oauth.administration.application.application.service.ApplicationCredentialAttemptProtector;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.protection.application.service.UserProtectionService;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import org.apollo.oauth.iam.authentication.application.service.LoginAuditApplicationService;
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
    private ApplicationCredentialAttemptProtector attemptProtector;
    @Mock
    private ApplicationCredentialAttemptProtector.AttemptProtection protection;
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
        when(protection.isLocked()).thenReturn(false);
        when(userRepository.getByTenantIdAndUsername("tenant-a", "alice")).thenReturn(user("tenant-a", "correct-password"));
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
        when(protection.isLocked()).thenReturn(false);
        when(userRepository.getByTenantIdAndUsername("tenant-a", "alice")).thenReturn(user("tenant-a", "other-password"));

        CredentialVerificationResult result = authenticator.authenticate(request());

        assertFalse(result.isAuthenticated());
        assertEquals(CredentialVerificationResult.Reason.INVALID_PASSWORD, result.reason());
        verify(protection).recordFailure();
        verify(protection, never()).recordSuccess();
        verify(loginAuditApplicationService).recordPasswordFailure(42L, "tenant-a");
    }

    @Test
    void unknownUserIsAnExpectedFailureAndStillCountsTheCredentialFailure() {
        when(protection.isLocked()).thenReturn(false);
        when(userRepository.getByTenantIdAndUsername("tenant-a", "alice")).thenReturn(null);

        CredentialVerificationResult result = authenticator.authenticate(request());

        assertFalse(result.isAuthenticated());
        assertEquals(CredentialVerificationResult.Reason.USER_NOT_FOUND, result.reason());
        verify(protection).recordFailure();
        verify(loginAuditApplicationService, never()).recordPasswordFailure(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void userRepositoryFailurePropagatesWithoutBeingConvertedToBadCredentials() {
        when(protection.isLocked()).thenReturn(false);
        IllegalStateException failure = new IllegalStateException("user store unavailable");
        when(userRepository.getByTenantIdAndUsername("tenant-a", "alice")).thenThrow(failure);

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
        when(userRepository.getByTenantIdAndUsername("tenant-a", "disabled")).thenReturn(
                user("tenant-a", "correct-password").setStatus(false));
        when(userRepository.getByTenantIdAndUsername("tenant-a", "alice")).thenReturn(
                user("tenant-b", "correct-password"));

        CredentialVerificationResult disabled = authenticator.authenticate(request("disabled"));
        CredentialVerificationResult crossTenant = authenticator.authenticate(request("alice"));

        assertEquals(CredentialVerificationResult.Reason.ACCOUNT_DISABLED, disabled.reason());
        assertEquals(CredentialVerificationResult.Reason.TENANT_MISMATCH, crossTenant.reason());
    }

    @Test
    void lockedAccountDoesNotReadTheUserStore() {
        when(protection.isLocked()).thenReturn(true);

        CredentialVerificationResult result = authenticator.authenticate(request());

        assertFalse(result.isAuthenticated());
        assertEquals(CredentialVerificationResult.Reason.ACCOUNT_LOCKED, result.reason());
        verify(userRepository, never()).getByTenantIdAndUsername(anyString(), anyString());
    }

    private CredentialVerificationRequest request() {
        return request("alice");
    }

    private CredentialVerificationRequest request(String username) {
        return new CredentialVerificationRequest(RegisteredClient.builder("master")
                .attributes(Collections.singletonMap("tenant_id", "tenant-a")).build(),
                username, "correct-password");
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
