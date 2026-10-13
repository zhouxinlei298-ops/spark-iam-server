package org.apollo.oauth.administration.platform.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.support.ArgumentException;
import org.apollo.oauth.administration.platform.application.model.TenantEmailConfigSaveDTO;
import org.apollo.oauth.administration.platform.application.model.TenantEmailConfigUpdateDTO;
import org.apollo.oauth.administration.platform.application.model.TenantEmailConfigVO;
import org.apollo.oauth.administration.platform.domain.repository.TenantEmailConfigRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantEmailConfig;
import org.apollo.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 租户邮箱配置服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ExtendWith(MockitoExtension.class)
class TenantEmailConfigServiceImplTest {

    @Mock
    private TenantEmailConfigRepository repository;

    private TenantEmailConfigServiceImpl service;

    @BeforeEach
    void setUp() {
        service =
                new TenantEmailConfigServiceImpl(
                        repository,
                        new TenantEmailPasswordEncryptionService(
                                new org.apollo.security.keyring.infrastructure.runtime
                                        .SecurityKeyringConfiguration()
                                        .tenantEmailPasswordCipher(
                                                org.apollo.oauth.keyringtest.KeyringTestSupport
                                                        .registry(
                                                                org.apollo.security.keyring.api
                                                                        .SecurityKeyPurpose
                                                                        .TENANT_EMAIL_PASSWORD_ENCRYPTION,
                                                                org.apollo.oauth.keyringtest
                                                                        .KeyringTestSupport
                                                                        .material("smtp-1")))),
                        new RequestContextCurrentTenantProvider());
        RequestLocalContextHolder.setTenantId("tenant-a");
    }

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void saveBindsTheCurrentTenantAndPersistsOnlyCiphertext() {
        when(repository.getOne(any())).thenReturn(null);
        when(repository.save(any(TenantEmailConfig.class))).thenReturn(true);

        assertTrue(service.save(request()));

        ArgumentCaptor<TenantEmailConfig> captor = ArgumentCaptor.forClass(TenantEmailConfig.class);
        verify(repository).save(captor.capture());
        TenantEmailConfig saved = captor.getValue();
        assertEquals("tenant-a", saved.getTenantId());
        assertNotEquals("smtp-password", saved.getPasswordEncrypted());
        assertTrue(saved.getPasswordEncrypted().contains("."));
        assertEquals("1", saved.getPasswordKeyVersion());
    }

    @Test
    void updateDoesNotAllowCrossTenantConfigurationAccess() {
        when(repository.getById(7L)).thenReturn(config("tenant-b"));

        assertThrows(
                ArgumentException.class,
                () ->
                        service.updateById(
                                new TenantEmailConfigUpdateDTO().setId(7L).setEnabled(false)));

        verify(repository, never()).updateById(any(TenantEmailConfig.class));
    }

    @Test
    void returnedViewDoesNotSerializePasswordCiphertextOrKeyVersion() throws Exception {
        TenantEmailConfig config = config("tenant-a");
        config.setPasswordEncrypted("ciphertext-value").setPasswordKeyVersion("1");
        when(repository.getById(7L)).thenReturn(config);

        TenantEmailConfigVO view = service.getById(7L);
        String json = new ObjectMapper().writeValueAsString(view);

        assertFalse(json.contains("ciphertext-value"));
        assertFalse(json.contains("passwordKeyVersion"));
        assertFalse(json.contains("passwordEncrypted"));
    }

    @Test
    void rejectsInvalidSmtpTransportConfigurationBeforePersistence() {
        when(repository.getOne(any())).thenReturn(null);
        TenantEmailConfigSaveDTO request = request().setEncryption("STARTTLS");

        assertThrows(ArgumentException.class, () -> service.save(request));

        verify(repository, never()).save(any(TenantEmailConfig.class));
    }

    private TenantEmailConfigSaveDTO request() {
        return new TenantEmailConfigSaveDTO()
                .setSmtpHost("smtp.example.com")
                .setSmtpPort(587)
                .setUsername("mailer")
                .setPassword("smtp-password")
                .setEncryption("TLS")
                .setFromAddress("no-reply@example.com")
                .setEnabled(true);
    }

    private TenantEmailConfig config(String tenantId) {
        return new TenantEmailConfig()
                .setId(7L)
                .setTenantId(tenantId)
                .setSmtpHost("smtp.example.com")
                .setSmtpPort(587)
                .setUsername("mailer")
                .setEncryption("TLS")
                .setFromAddress("no-reply@example.com")
                .setEnabled(true)
                .setPasswordEncrypted("existing.ciphertext")
                .setPasswordKeyVersion("1");
    }
}
