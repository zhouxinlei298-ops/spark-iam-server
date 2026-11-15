package com.github.sparkzxl.oauth.administration.authentication.application.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantPasskeyRpConfigSaveCommand;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantPasskeyConfigRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantPasskeyConfig;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestLocalContextScope;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 租户PasskeyRP配置应用服务测试
 * </p>
 * <p>
 * 固定保存校验（WebAuthn 协议规则）、{@code rp_id} 保护与租户初始化播种默认值。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@ExtendWith(MockitoExtension.class)
class TenantPasskeyRpConfigApplicationServiceTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private TenantPasskeyConfigRepository repository;
    @Mock
    private TenantInfoRepository tenantInfoRepository;
    @Mock
    private PasskeyCredentialRepository passkeyCredentialRepository;
    @Mock
    private com.github.sparkzxl.oauth.administration.platform.application.service.TenantInteractionFrontendApplicationService interactionFrontendApplicationService;

    private TenantPasskeyRpConfigApplicationService service;

    @BeforeEach
    void setUp() {
        service = new TenantPasskeyRpConfigApplicationService(repository, tenantInfoRepository,
                passkeyCredentialRepository, new RequestLocalContextScope(), interactionFrontendApplicationService);
    }

    @Test
    void saveRejectsRpIdOutsideStoredOrigins() {
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(tenant());

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service.save(command("evil.example.net", Collections.singletonList("https://localhost:3000"))));

        assertThat(exception.getMessage()).contains("WebAuthn");
    }

    @Test
    void saveRejectsEmptyOrigins() {
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(tenant());

        assertThrows(IllegalArgumentException.class,
                () -> service.save(command("localhost", Collections.emptyList())));
    }

    @Test
    void saveRejectsRpIdChangeWhenActiveCredentialExists() {
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(tenant());
        when(repository.findByTenantId(TENANT)).thenReturn(Optional.of(existing("legacy.localhost")));
        when(passkeyCredentialRepository.existsActiveByTenant(TENANT)).thenReturn(true);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service.save(command("localhost", Collections.singletonList("https://localhost:3000"))));

        assertThat(exception.getMessage()).contains("先撤销全部凭据");
    }

    @Test
    void saveAllowsRpIdChangeWithoutActiveCredential() {
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(tenant());
        when(repository.findByTenantId(TENANT)).thenReturn(Optional.of(existing("legacy.localhost")));
        when(passkeyCredentialRepository.existsActiveByTenant(TENANT)).thenReturn(false);
        when(repository.updateById(any(TenantPasskeyConfig.class))).thenReturn(true);

        assertTrue(service.save(command("localhost", Collections.singletonList("https://localhost:3000"))));
    }

    @Test
    void saveAcceptsUniqueHttpsOriginsCoveredByRpId() {
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(tenant());
        when(repository.findByTenantId(TENANT)).thenReturn(Optional.empty());
        when(repository.save(any(TenantPasskeyConfig.class))).thenReturn(true);

        assertTrue(service.save(command("localhost",
                Arrays.asList("https://localhost:3000", "https://localhost:3000"))));

        ArgumentCaptor<TenantPasskeyConfig> captor = ArgumentCaptor.forClass(TenantPasskeyConfig.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getOrigins())
                .isEqualTo("https://localhost:3000");
        assertTrue(Boolean.TRUE.equals(captor.getValue().getEnabled()));
    }

    @Test
    void saveAcceptsLoopbackHttpOrigin() {
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(tenant());
        when(repository.findByTenantId(TENANT)).thenReturn(Optional.empty());
        when(repository.save(any(TenantPasskeyConfig.class))).thenReturn(true);

        assertTrue(service.save(command("localhost", Collections.singletonList("http://localhost:3000"))));

        ArgumentCaptor<TenantPasskeyConfig> captor = ArgumentCaptor.forClass(TenantPasskeyConfig.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getOrigins()).isEqualTo("http://localhost:3000");
    }

    @Test
    void saveAcceptsIntranetHttpOrigin() {
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(tenant());
        when(repository.findByTenantId(TENANT)).thenReturn(Optional.empty());
        when(repository.save(any(TenantPasskeyConfig.class))).thenReturn(true);

        assertTrue(service.save(command("intranet.example.net",
                Collections.singletonList("http://intranet.example.net"))));
    }

    @Test
    void saveRejectsNonAbsoluteOrigin() {
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(tenant());

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service.save(command("intranet.example.net",
                        Collections.singletonList("intranet.example.net"))));

        assertThat(exception.getMessage()).contains("WebAuthn");
    }

    @Test
    void provisioningSeedsDisabledConfigurationWithoutDerivedOrigins() {
        when(repository.findByTenantId(TENANT)).thenReturn(Optional.empty());
        when(repository.save(any(TenantPasskeyConfig.class))).thenReturn(true);

        assertTrue(service.provisionDefault(TENANT));

        ArgumentCaptor<TenantPasskeyConfig> captor = ArgumentCaptor.forClass(TenantPasskeyConfig.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getRpId()).isEmpty();
        assertThat(captor.getValue().getOrigins()).isEmpty();
        assertFalse(Boolean.TRUE.equals(captor.getValue().getEnabled()));
    }

    private static TenantInfo tenant() {
        return new TenantInfo().setTenantId(TENANT).setName("Tenant A").setStatus(true);
    }

    private static TenantPasskeyConfig existing(String rpId) {
        return new TenantPasskeyConfig().setId(1L).setTenantId(TENANT).setEnabled(true)
                .setRpId(rpId).setOrigins("https://localhost:3000").setVersion(0);
    }

    private static TenantPasskeyRpConfigSaveCommand command(String rpId, java.util.List<String> origins) {
        return new TenantPasskeyRpConfigSaveCommand()
                .setTenantId(TENANT).setEnabled(true).setRpId(rpId).setOrigins(origins).setVersion(0);
    }

}
