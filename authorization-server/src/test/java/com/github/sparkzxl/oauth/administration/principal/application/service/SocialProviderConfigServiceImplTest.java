package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialProviderConfigServiceImpl;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderSecretAuditRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 社交提供方配置服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class SocialProviderConfigServiceImplTest {

    @Mock
    private SocialProviderConfigRepository socialProviderConfigRepository;
    @Mock
    private SocialProviderSecretAuditRepository socialProviderSecretAuditRepository;

    @Test
    void enablingConfigurationRequiresAStoredSecret() {
        when(socialProviderConfigRepository.getById(7L))
                .thenReturn(new SocialProviderConfig().setId(7L).setSecretState("PENDING_IMPORT"));

        assertThrows(RuntimeException.class, () -> service().updateStatus(7L, true));
    }

    @Test
    void enablingReadyConfigurationUpdatesOnlyItsStatus() {
        when(socialProviderConfigRepository.getById(7L))
                .thenReturn(new SocialProviderConfig().setId(7L).setSecretState("READY"));
        when(socialProviderConfigRepository.update(any(SocialProviderConfig.class), any(LambdaUpdateWrapper.class)))
                .thenReturn(true);
        ArgumentCaptor<SocialProviderConfig> configurationCaptor = ArgumentCaptor.forClass(SocialProviderConfig.class);

        assertTrue(service().updateStatus(7L, true));

        verify(socialProviderConfigRepository).update(configurationCaptor.capture(), any(LambdaUpdateWrapper.class));
        assertEquals(Boolean.TRUE, configurationCaptor.getValue().getStatus());
        assertNull(configurationCaptor.getValue().getClientSecretRef());
    }

    private SocialProviderConfigServiceImpl service() {
        return new SocialProviderConfigServiceImpl(socialProviderConfigRepository,
                socialProviderSecretAuditRepository, null);
    }
}
