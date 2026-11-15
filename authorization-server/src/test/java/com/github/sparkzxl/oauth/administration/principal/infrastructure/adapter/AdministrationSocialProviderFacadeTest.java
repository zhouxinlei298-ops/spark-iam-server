package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialProviderSnapshot;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProvider;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 管理社交提供方Facade测试。
 *
 * @author zhouxinlei
 * @since 2026-07-28
 */
@ExtendWith(MockitoExtension.class)
class AdministrationSocialProviderFacadeTest {

    @Mock
    private SocialProviderConfigRepository socialProviderConfigRepository;
    @Mock
    private SocialProviderRepository socialProviderRepository;

    private AdministrationSocialProviderFacade facade;

    @BeforeEach
    void setUp() {
        facade = new AdministrationSocialProviderFacade(socialProviderConfigRepository, socialProviderRepository);
    }

    @Test
    void findsEnabledProviderByPublicIdWithoutTenantContext() {
        SocialProviderConfig configuration = configuration(1L, "github-acme", "tenant-a", 11L);
        when(socialProviderConfigRepository.findEnabledByPublicIdForProtocol("github-acme"))
                .thenReturn(configuration);
        when(socialProviderRepository.findEnabledByIdForProtocol(11L)).thenReturn(provider(11L, "github"));

        Optional<SocialProviderSnapshot> snapshot = facade.findEnabledByPublicId(" github-acme ");

        assertTrue(snapshot.isPresent());
        assertEquals("tenant-a", snapshot.get().getTenantId());
        assertEquals("github-acme", snapshot.get().getPublicId());
        assertEquals("GitHub", snapshot.get().getDisplayName());
        verify(socialProviderConfigRepository).findEnabledByPublicIdForProtocol("github-acme");
        verify(socialProviderRepository).findEnabledByIdForProtocol(11L);
    }

    @Test
    void listsEnabledProvidersUsingExplicitTenant() {
        List<SocialProviderConfig> configurations = Arrays.asList(
                configuration(1L, "github-acme", "tenant-a", 11L),
                configuration(2L, "wechat-acme", "tenant-a", 12L));
        when(socialProviderConfigRepository.listEnabledByTenantIdForProtocol("tenant-a"))
                .thenReturn(configurations);
        when(socialProviderRepository.findEnabledByIdForProtocol(11L)).thenReturn(provider(11L, "github"));
        when(socialProviderRepository.findEnabledByIdForProtocol(12L)).thenReturn(provider(12L, "wechat"));

        List<SocialProviderSnapshot> snapshots = facade.findEnabledByTenantId(" tenant-a ");

        assertEquals(2, snapshots.size());
        assertEquals("github-acme", snapshots.get(0).getPublicId());
        assertEquals("wechat-acme", snapshots.get(1).getPublicId());
        verify(socialProviderConfigRepository).listEnabledByTenantIdForProtocol("tenant-a");
        verify(socialProviderRepository, times(1)).findEnabledByIdForProtocol(11L);
        verify(socialProviderRepository, times(1)).findEnabledByIdForProtocol(12L);
    }

    @Test
    void ignoresBlankLookupKeys() {
        assertFalse(facade.findEnabledByPublicId(" ").isPresent());
        assertTrue(facade.findEnabledByTenantId(" ").isEmpty());

        verifyNoInteractions(socialProviderConfigRepository, socialProviderRepository);
    }

    private SocialProviderConfig configuration(Long id, String publicId, String tenantId, Long providerId) {
        return new SocialProviderConfig().setId(id).setPublicId(publicId).setTenantId(tenantId)
                .setProviderId(providerId).setConfigCode(publicId).setClientId("client-id")
                .setClientSecretRef("vault://secret").setEntryMode("SELECT")
                .setBindingPolicy("REQUIRE_EXISTING");
    }

    private SocialProvider provider(Long id, String code) {
        return new SocialProvider().setId(id).setProviderCode(code).setDisplayName("GitHub")
                .setIcon("https://assets.example.com/" + code + ".svg").setAdapterType("JUSTAUTH")
                .setAdapterSource(code);
    }
}
