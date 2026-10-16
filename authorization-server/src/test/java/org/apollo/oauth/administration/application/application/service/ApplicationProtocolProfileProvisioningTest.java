package org.apollo.oauth.administration.application.application.service;

import java.math.BigDecimal;
import java.util.Collections;
import org.apollo.oauth.administration.application.application.model.ApplicationSaveDTO;
import org.apollo.oauth.administration.application.domain.repository.*;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClient;
import org.apollo.oauth.administration.authentication.application.service.TenantAuthenticationFlowProvisioner;
import org.apollo.oauth.administration.platform.domain.repository.AutoSegmentSequenceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 默认 profile 必须复用已保存应用的可信身份，登记失败不得继续初始化客户端。 */
@ExtendWith(MockitoExtension.class)
class ApplicationProtocolProfileProvisioningTest {
    @Mock private ApplicationRepository applicationRepository;
    @Mock private ApplicationProtocolProfileRepository applicationProtocolProfileRepository;
    @Mock private ApplicationClientRepository applicationClientRepository;
    @Mock private ApplicationClientSecretRepository applicationClientSecretRepository;
    @Mock private ApplicationMfaRepository applicationMfaRepository;
    @Mock private ApplicationResourceRepository applicationResourceRepository;
    @Mock private ApplicationClientScopeRepository applicationClientScopeRepository;
    @Mock private ApplicationScopeUserRepository applicationScopeUserRepository;
    @Mock private AutoSegmentSequenceRepository autoSegmentSequenceRepository;
    @Mock private ApplicationProvisioningPolicy applicationProvisioningPolicy;
    @Mock private TenantAuthenticationFlowProvisioner tenantAuthenticationFlowProvisioner;
    @Mock private ApplicationClientAdmissionValidator applicationClientAdmissionValidator;
    @InjectMocks private ApplicationServiceImpl service;

    private void prepare() {
        when(autoSegmentSequenceRepository.getSegmentSequenceId("application")).thenReturn(BigDecimal.ONE);
        when(applicationProvisioningPolicy.defaultClient(any())).thenReturn(new ApplicationClient());
        when(applicationProvisioningPolicy.defaultScopeCodes(any())).thenReturn(Collections.emptySet());
        when(applicationRepository.save(any())).thenAnswer(invocation -> {
            Application saved = invocation.getArgument(0);
            saved.setTenantId("stored-tenant"); saved.setCreatedBy(7L);
            return true;
        });
    }
    @Test
    void registersDefaultUsingSavedApplicationRatherThanSubmittedTenant() {
        prepare();
        assertThat(service.save(new ApplicationSaveDTO().setTenantId("submitted-tenant"))).isTrue();
        verify(applicationProtocolProfileRepository).createDefault("AP1", "stored-tenant", 7L);
        verify(applicationClientRepository).save(any());
    }
    @Test
    void failsApplicationCreationWhenDefaultRegistrationFails() {
        prepare();
        doThrow(new IllegalStateException("profile persistence rejected"))
                .when(applicationProtocolProfileRepository).createDefault("AP1", "stored-tenant", 7L);
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO()))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(applicationClientRepository, tenantAuthenticationFlowProvisioner);
    }
}
