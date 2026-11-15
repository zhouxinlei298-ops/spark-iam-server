package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.IdentitySnapshotNotFoundException;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 管理用户身份查询测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class AdministrationUserIdentityQueryTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProtectionService userProtectionService;

    private AdministrationUserIdentityQuery query;

    @BeforeEach
    void setUp() {
        query = new AdministrationUserIdentityQuery(userRepository, userProtectionService, () -> null);
    }

    @Test
    void mapsOneActiveUserReadToAnIdentitySnapshotWithoutCredentials() {
        when(userRepository.getByIdIgnoreTenant(42L)).thenReturn(activeUser("tenant-a"));
        when(userProtectionService.maskedValues("tenant-a", 42L,
                Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE)))
                .thenReturn(protectedValues("a****@example.com", "138****8000"));

        AuthenticatedIdentitySnapshot result = query.findBySubjectId(SubjectId.of("42"));

        assertEquals("42", result.getSubjectId().getValue());
        assertEquals("tenant-a", result.getTenantId().getValue());
        assertEquals("alice-z", result.getDisplayName());
        assertEquals("a****@example.com", result.getEmail());
        assertEquals("138****8000", result.getPhoneNumber());
        assertEquals("10", result.getAttributes().get("organization_id"));
        assertEquals("U-42", result.getAttributes().get("user_code"));
        assertFalse(Arrays.stream(AuthenticatedIdentitySnapshot.class.getDeclaredFields())
                .anyMatch(field -> field.getName().toLowerCase().contains("password")));
        verify(userRepository, times(1)).getByIdIgnoreTenant(42L);
        verify(userProtectionService, times(1)).maskedValues("tenant-a", 42L,
                Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE));
    }

    @Test
    void resolvesUsernameOnlyInsideTheTrustedTenantScope() {
        when(userRepository.getByTenantIdAndUsername("tenant-a", "alice"))
                .thenReturn(activeUser("tenant-a"));
        when(userProtectionService.maskedValues("tenant-a", 42L,
                Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE)))
                .thenReturn(protectedValues(null, null));

        AuthenticatedIdentitySnapshot result = query.findByUsername("tenant-a", "alice");

        assertEquals("alice", result.getUsername());
        verify(userRepository).getByTenantIdAndUsername("tenant-a", "alice");
    }

    @Test
    void distinguishesMissingDisabledAndCrossTenantUsers() {
        when(userRepository.getByTenantIdAndUsername("tenant-a", "missing")).thenReturn(null);
        when(userRepository.getByTenantIdAndUsername("tenant-a", "disabled")).thenReturn(
                activeUser("tenant-a").setStatus(false));
        when(userRepository.getByTenantIdAndUsername("tenant-a", "alice")).thenReturn(
                activeUser("tenant-b"));

        assertEquals(IdentitySnapshotNotFoundException.Reason.USER_NOT_FOUND,
                assertThrows(IdentitySnapshotNotFoundException.class,
                        () -> query.findByUsername("tenant-a", "missing")).reason());
        assertEquals(IdentitySnapshotNotFoundException.Reason.USER_DISABLED,
                assertThrows(IdentitySnapshotNotFoundException.class,
                        () -> query.findByUsername("tenant-a", "disabled")).reason());
        assertEquals(IdentitySnapshotNotFoundException.Reason.TENANT_MISMATCH,
                assertThrows(IdentitySnapshotNotFoundException.class,
                        () -> query.findByUsername("tenant-a", "alice")).reason());
    }

    private User activeUser(String tenantId) {
        return new User()
                .setId(42L)
                .setUsername("alice")
                .setName("Alice Zhang")
                .setNickname("alice-z")
                .setUserCode("U-42")
                .setUserType("employee")
                .setUserTypeName("员工")
                .setPassword("must-not-cross-the-boundary")
                .setEmail("adp:v1:email-ciphertext")
                .setPhoneNumber("adp:v1:phone-ciphertext")
                .setTenantId(tenantId)
                .setStatus(Boolean.TRUE)
                .setOrganizationId(10L);
    }

    private static Map<String, String> protectedValues(String email, String phoneNumber) {
        Map<String, String> values = new HashMap<>();
        values.put(ProtectedFieldCode.USER_EMAIL, email);
        values.put(ProtectedFieldCode.USER_PHONE, phoneNumber);
        return values;
    }
}
