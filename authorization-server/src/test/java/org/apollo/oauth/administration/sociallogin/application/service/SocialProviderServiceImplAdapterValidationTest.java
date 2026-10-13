package org.apollo.oauth.administration.sociallogin.application.service;

import org.apollo.oauth.administration.sociallogin.application.model.SocialProviderSaveDTO;
import org.apollo.oauth.administration.sociallogin.application.model.SocialProviderUpdateDTO;
import org.apollo.oauth.administration.sociallogin.application.service.SocialProviderServiceImpl;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialProviderRepository;
import org.apollo.oauth.iam.authentication.infrastructure.security.JustAuthSourceAllowlist;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 社交提供方服务实现适配器校验测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class SocialProviderServiceImplAdapterValidationTest {

    @Mock
    private SocialProviderRepository socialProviderRepository;
    @Mock
    private JustAuthSourceAllowlist justAuthSourceAllowlist;

    private SocialProviderServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SocialProviderServiceImpl(socialProviderRepository, justAuthSourceAllowlist);
    }

    @Test
    void saveAllowsValidJustAuthSource() {
        when(justAuthSourceAllowlist.isAllowed("gitee")).thenReturn(true);
        SocialProviderSaveDTO dto = new SocialProviderSaveDTO()
                .setAdapterType("justauth").setAdapterSource("gitee").setProviderCode("gitee");
        when(socialProviderRepository.save(org.mockito.ArgumentMatchers.any())).thenReturn(true);

        service.save(dto);

        verify(socialProviderRepository).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void saveRejectsNonJustAuthAdapterType() {
        SocialProviderSaveDTO dto = new SocialProviderSaveDTO()
                .setAdapterType("custom_oidc").setAdapterSource("gitee");

        assertThrows(RuntimeException.class, () -> service.save(dto));
        verify(socialProviderRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void saveRejectsDisallowedSource() {
        when(justAuthSourceAllowlist.isAllowed("com.evil.Adapter")).thenReturn(false);
        SocialProviderSaveDTO dto = new SocialProviderSaveDTO()
                .setAdapterType("justauth").setAdapterSource("com.evil.Adapter");

        assertThrows(RuntimeException.class, () -> service.save(dto));
        verify(socialProviderRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void updateRejectsEndpointUrlAsSource() {
        when(justAuthSourceAllowlist.isAllowed("https://evil.example/auth")).thenReturn(false);
        SocialProviderUpdateDTO dto = new SocialProviderUpdateDTO()
                .setId(1L).setAdapterType("justauth").setAdapterSource("https://evil.example/auth");

        assertThrows(RuntimeException.class, () -> service.updateById(dto));
        verify(socialProviderRepository, never()).update(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }
}
