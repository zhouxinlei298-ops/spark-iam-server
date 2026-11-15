package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.github.sparkzxl.oauth.administration.authentication.domain.repository.MfaTrustedDeviceRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.MfaTrustedDevice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * MFA可信设备服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ExtendWith(MockitoExtension.class)
class MfaTrustedDeviceServiceImplTest {

    @Mock
    private MfaTrustedDeviceRepository mfaTrustedDeviceRepository;

    private MfaTrustedDeviceServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new MfaTrustedDeviceServiceImpl(mfaTrustedDeviceRepository);
    }

    @Test
    void revokeDelegatesToRepository() {
        when(mfaTrustedDeviceRepository.revoke(42L)).thenReturn(true);
        assertTrue(service.revoke(42L));
        verify(mfaTrustedDeviceRepository).revoke(42L);
    }

    @Test
    void revokeReturnsFalseWhenNoRowAffected() {
        when(mfaTrustedDeviceRepository.revoke(99L)).thenReturn(false);
        assertFalse(service.revoke(99L));
    }

    @Test
    void issueDeviceInsertsWhenNoExisting() {
        when(mfaTrustedDeviceRepository.findByTuple("tenant-a", 1L, "master", "hash-1")).thenReturn(null);
        when(mfaTrustedDeviceRepository.save(any(MfaTrustedDevice.class))).thenReturn(true);

        boolean issued = service.issueDevice("tenant-a", 1L, "master", "hash-1",
                "urn:spark-iam:acr:mfa", 2592000, "UA", "1.2.3.4");

        assertTrue(issued);
        ArgumentCaptor<MfaTrustedDevice> captor = ArgumentCaptor.forClass(MfaTrustedDevice.class);
        verify(mfaTrustedDeviceRepository).save(captor.capture());
        MfaTrustedDevice saved = captor.getValue();
        assertEquals("tenant-a", saved.getTenantId());
        assertEquals("master", saved.getAppId());
        assertEquals(1L, saved.getUserId());
        assertEquals("hash-1", saved.getDeviceHash());
        assertEquals("urn:spark-iam:acr:mfa", saved.getAcr());
        assertEquals("UA", saved.getUserAgent());
        assertEquals("1.2.3.4", saved.getClientIp());
        assertNull(saved.getRevokedAt());
        assertNotNull(saved.getExpiresAt());
        verify(mfaTrustedDeviceRepository, never()).updateById(any());
    }

    @Test
    void issueDeviceUpdatesExistingAndClearsRevocation() {
        MfaTrustedDevice existing = new MfaTrustedDevice()
                .setTenantId("tenant-a").setAppId("master").setUserId(1L).setDeviceHash("hash-1");
        existing.setId(7L);
        when(mfaTrustedDeviceRepository.findByTuple("tenant-a", 1L, "master", "hash-1"))
                .thenReturn(existing);
        when(mfaTrustedDeviceRepository.updateById(any(MfaTrustedDevice.class))).thenReturn(true);

        boolean issued = service.issueDevice("tenant-a", 1L, "master", "hash-1",
                "urn:spark-iam:acr:mfa-strong", 86400, null, null);

        assertTrue(issued);
        verify(mfaTrustedDeviceRepository).updateById(existing);
        assertEquals("urn:spark-iam:acr:mfa-strong", existing.getAcr());
        assertNull(existing.getRevokedAt());
        verify(mfaTrustedDeviceRepository, never()).save(any());
    }

    @Test
    void issueDeviceRejectsMissingArguments() {
        assertFalse(service.issueDevice(null, 1L, "master", "hash", "acr", 3600, null, null));
        assertFalse(service.issueDevice("t", null, "master", "hash", "acr", 3600, null, null));
        assertFalse(service.issueDevice("t", 1L, null, "hash", "acr", 3600, null, null));
        assertFalse(service.issueDevice("t", 1L, "master", null, "acr", 3600, null, null));
        assertFalse(service.issueDevice("t", 1L, "master", "hash", "acr", null, null, null));
        assertFalse(service.issueDevice("t", 1L, "master", "hash", "acr", 0, null, null));
        verify(mfaTrustedDeviceRepository, never()).findByTuple(any(), any(), any(), any());
    }
}
