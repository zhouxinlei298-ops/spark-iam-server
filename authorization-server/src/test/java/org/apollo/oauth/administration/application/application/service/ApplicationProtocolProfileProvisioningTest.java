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

    @Test
    void customIdIsTrimmedAndSharedByAllDependentProvisioningWithoutSequenceAllocation() {
        when(applicationProvisioningPolicy.defaultClient(any())).thenAnswer(invocation ->
                new ApplicationClient().setAppId(((Application) invocation.getArgument(0)).getAppId()));
        when(applicationProvisioningPolicy.defaultScopeCodes(any())).thenReturn(Collections.emptySet());
        when(applicationRepository.save(any())).thenReturn(true);
        assertThat(service.save(new ApplicationSaveDTO().setTenantId("platform-iam")
                .setAppId("  apollo-iam-introspection  "))).isTrue();
        verifyNoInteractions(autoSegmentSequenceRepository);
        verify(applicationRepository).existsByAppIdGlobally("apollo-iam-introspection");
        verify(applicationRepository).save(argThat(app -> "apollo-iam-introspection".equals(app.getAppId())));
        verify(applicationClientRepository).save(argThat(client -> "apollo-iam-introspection".equals(client.getAppId())));
        verify(applicationProtocolProfileRepository).createDefault(eq("apollo-iam-introspection"), eq("platform-iam"), any());
        verify(applicationClientScopeRepository).replaceByAppId("platform-iam", "apollo-iam-introspection", Collections.emptySet());
        verify(applicationProvisioningPolicy).defaultMfa("apollo-iam-introspection");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.NullAndEmptySource
    @org.junit.jupiter.params.provider.ValueSource(strings = {"   "})
    void absentOrBlankIdKeepsAutomaticGeneration(String requested) {
        prepare();
        assertThat(service.save(new ApplicationSaveDTO().setAppId(requested))).isTrue();
        verify(applicationRepository).existsByAppIdGlobally("AP1");
        verify(applicationRepository).save(argThat(app -> "AP1".equals(app.getAppId())));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"AP123", "ap123", "App", "app_id", "app/id", "-app",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void invalidOrReservedCustomIdFailsBeforeAnyWrite(String requested) {
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO().setAppId(requested)))
                .isInstanceOf(RuntimeException.class);
        verifyNoInteractions(applicationRepository, autoSegmentSequenceRepository, applicationProvisioningPolicy,
                applicationClientRepository, applicationProtocolProfileRepository);
    }

    @Test
    void globalConflictFailsBeforeProvisioningWithoutFallingBackToGeneratedId() {
        when(applicationRepository.existsByAppIdGlobally("taken-id")).thenReturn(true);
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO().setTenantId("another-tenant").setAppId("taken-id")))
                .isInstanceOf(RuntimeException.class).hasMessageContaining("应用标识已被使用");
        verify(applicationRepository, never()).save(any());
        verifyNoInteractions(autoSegmentSequenceRepository, applicationProvisioningPolicy,
                applicationClientRepository, applicationProtocolProfileRepository);
    }

    @Test
    void generatedCollisionFailsClosedWithoutPartialProvisioning() {
        when(autoSegmentSequenceRepository.getSegmentSequenceId("application")).thenReturn(BigDecimal.ONE);
        when(applicationRepository.existsByAppIdGlobally("AP1")).thenReturn(true);
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO()))
                .isInstanceOf(RuntimeException.class).hasMessageContaining("应用标识已被使用");
        verifyNoInteractions(applicationProvisioningPolicy, applicationClientRepository, applicationProtocolProfileRepository);
    }

    @Test
    void insertConflictStopsAllDependentWritesAndCreationIsTransactional() throws Exception {
        when(applicationProvisioningPolicy.defaultClient(any())).thenReturn(new ApplicationClient());
        when(applicationProvisioningPolicy.defaultScopeCodes(any())).thenReturn(Collections.emptySet());
        when(applicationRepository.save(any())).thenThrow(new IllegalStateException("namespace conflict"));
        assertThatThrownBy(() -> service.save(new ApplicationSaveDTO().setAppId("claimed-id")))
                .hasMessage("namespace conflict");
        verifyNoInteractions(applicationProtocolProfileRepository, applicationClientRepository,
                applicationClientSecretRepository, applicationClientScopeRepository,
                applicationMfaRepository, tenantAuthenticationFlowProvisioner);
        org.springframework.transaction.annotation.Transactional transaction = ApplicationServiceImpl.class
                .getMethod("save", ApplicationSaveDTO.class)
                .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertThat(transaction).isNotNull();
        assertThat(transaction.rollbackFor()).contains(Exception.class);
        assertThat(java.util.Arrays.stream(org.apollo.oauth.administration.application.application.model.ApplicationUpdateDTO.class
                .getDeclaredFields()).map(java.lang.reflect.Field::getName)).doesNotContain("appId");
    }
}
