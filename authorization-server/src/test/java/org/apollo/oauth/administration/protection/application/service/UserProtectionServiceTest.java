package org.apollo.oauth.administration.protection.application.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.protection.read.application.ProtectedFieldProjectionReader;
import org.apollo.protection.sdk.exception.ProtectedWriteException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 用户保护投影只读服务测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@ExtendWith(MockitoExtension.class)
class UserProtectionServiceTest {

    private static final String TENANT_ID = "tenant-a";

    @Mock
    private ProtectedFieldProjectionReader projectionReader;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserRoleRelationRepository userRoleRelationRepository;
    @Mock
    private CurrentTenantProvider currentTenantProvider;

    private UserProtectionService service;

    @BeforeEach
    void setUp() {
        service = new UserProtectionService(projectionReader, userRepository, userRoleRelationRepository,
                currentTenantProvider);
    }

    @Test
    void findActiveUsersUsesProjectionPortOwnerIds() {
        User active = new User().setId(9L).setStatus(Boolean.TRUE);
        when(currentTenantProvider.currentTenantId()).thenReturn(TENANT_ID);
        when(projectionReader.findOwnerIdsByExactValue(TENANT_ID, ProtectionOwnerType.USER.getCode(),
                ProtectedFieldCode.USER_PHONE, "13800000000")).thenReturn(Collections.singletonList(9L));
        when(userRepository.list(org.mockito.ArgumentMatchers.any())).thenReturn(Collections.singletonList(active));

        assertEquals(Collections.singletonList(active), service.findActiveUsers("13800000000"));
        verify(projectionReader).findOwnerIdsByExactValue(TENANT_ID, ProtectionOwnerType.USER.getCode(),
                ProtectedFieldCode.USER_PHONE, "13800000000");
    }

    @Test
    void findActiveUserByOrganizationPassesOwnerIdsInsteadOfIndex() {
        User active = new User().setId(9L).setStatus(Boolean.TRUE);
        when(currentTenantProvider.currentTenantId()).thenReturn(TENANT_ID);
        when(projectionReader.findOwnerIdsByExactValue(TENANT_ID, ProtectionOwnerType.USER.getCode(),
                ProtectedFieldCode.USER_PHONE, "13800000000")).thenReturn(Collections.singletonList(9L));
        when(userRoleRelationRepository.getUserByOrganizationIdsAndOwnerIds(Collections.singletonList(7L), TENANT_ID,
                Collections.singletonList(9L))).thenReturn(active);

        assertEquals(active, service.findActiveUserByOrganization("13800000000", Collections.singletonList(7L)));
    }

    @Test
    void maskedReadsDelegateToProjectionPort() {
        when(currentTenantProvider.currentTenantId()).thenReturn(TENANT_ID);
        Map<Long, String> valuesByOwner = new HashMap<>();
        valuesByOwner.put(9L, "***");
        Map<String, String> valuesByField = new HashMap<>();
        valuesByField.put(ProtectedFieldCode.USER_EMAIL, "***");
        when(projectionReader.maskedValues(TENANT_ID, ProtectionOwnerType.USER.getCode(),
                Arrays.asList(9L, 10L), ProtectedFieldCode.USER_PHONE)).thenReturn(valuesByOwner);
        when(projectionReader.maskedValuesByField(TENANT_ID, ProtectionOwnerType.USER.getCode(), 9L,
                Arrays.asList(ProtectedFieldCode.USER_PHONE, ProtectedFieldCode.USER_EMAIL))).thenReturn(valuesByField);
        when(projectionReader.maskedValue(TENANT_ID, ProtectionOwnerType.USER.getCode(), 9L,
                ProtectedFieldCode.USER_PHONE)).thenReturn("***");

        assertEquals(valuesByOwner, service.maskedValues(Arrays.asList(9L, 10L), ProtectedFieldCode.USER_PHONE));
        assertEquals(valuesByField, service.maskedValues(TENANT_ID, 9L,
                Arrays.asList(ProtectedFieldCode.USER_PHONE, ProtectedFieldCode.USER_EMAIL)));
        assertEquals("***", service.maskedValue(TENANT_ID, 9L, ProtectedFieldCode.USER_PHONE));
    }

    @Test
    void currentTenantIsRequiredFailClosed() {
        when(currentTenantProvider.currentTenantId()).thenReturn(" ");

        assertThrows(ProtectedWriteException.class, () -> service.currentTenantId());
        verifyNoInteractions(projectionReader);
    }
}
