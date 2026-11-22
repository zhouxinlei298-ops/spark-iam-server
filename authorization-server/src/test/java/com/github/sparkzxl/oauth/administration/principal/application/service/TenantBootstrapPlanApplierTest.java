package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.principal.application.model.RBACDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantBootstrapTemplateRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.port.ApplicationProvisioningPort;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantAdminBootstrapDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapApplicationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.port.PlatformTemplateProvisioningPort;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * 租户引导计划Applier测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TenantBootstrapPlanApplierTest {

    private static final String PASSWORD = "Bootstrap!234A";

    @Mock
    private RoleRepository roleRepository;
    @Mock
    private RoleGroupRepository roleGroupRepository;
    @Mock
    private StationGroupRepository stationGroupRepository;
    @Mock
    private OrganizationGroupRepository organizationGroupRepository;
    @Mock
    private PlatformTemplateProvisioningPort platformTemplateProvisioningPort;
    @Mock
    private UserService userService;
    @Mock
    private ApplicationProvisioningPort applicationService;

    private TenantBootstrapPlanApplier applier;

    @BeforeEach
    void setUp() {
        applier = new TenantBootstrapPlanApplier(roleRepository, roleGroupRepository, stationGroupRepository,
                organizationGroupRepository, platformTemplateProvisioningPort, userService,
                applicationService, mock(PrincipalDefaultsService.class));
    }

    @Test
    void applyMasterRoleAssociationApplicationsAndTemplateFields() {
        TenantInfoSaveDTO request = new TenantInfoSaveDTO()
                .setName("Tenant A")
                .setRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11")
                .setAdmin(new TenantAdminBootstrapDTO().setUsername("tenant-admin").setPassword(PASSWORD))
                .setApplications(java.util.Collections.singletonList(
                        new TenantBootstrapApplicationDTO().setAppType("pc").setAppName("工作台").setRedirectUri("https://tenant-a.example.com/callback")
                                .setLogoutRedirectUri("https://tenant-a.example.com/logout-callback").setAppUrl("https://tenant-a.example.com")));
        TenantBootstrapPlan plan = new TenantBootstrapPlanService(new TenantBootstrapPlanLoader(
                new TenantBootstrapTemplateCache(), nullRepo()), new com.github.sparkzxl.oauth.administration.shared.contract.application.ApolloClientSpecification()).prepare(request);
        Role masterRole = plan.getMasterRole();
        masterRole.setId(99L);
        TenantInfo tenantInfo = new TenantInfo().setName("Tenant A").setTenantId("tenant-a");

        applier.apply(tenantInfo, plan);

        verify(roleRepository).save(masterRole);
        ArgumentCaptor<UserSaveDTO> userCaptor = ArgumentCaptor.forClass(UserSaveDTO.class);
        verify(userService).save(userCaptor.capture());
        RBACDTO rbac = userCaptor.getValue().getRbacData();
        assertThat(rbac.getRbac0().getRoleIdList()).containsExactly(99L);

        ArgumentCaptor<ApplicationSaveDTO> applicationCaptor = ArgumentCaptor.forClass(ApplicationSaveDTO.class);
        verify(applicationService, org.mockito.Mockito.times(1)).provision(applicationCaptor.capture());
        assertThat(applicationCaptor.getAllValues()).extracting("appName")
                .containsExactly("工作台");
        assertThat(applicationCaptor.getAllValues()).extracting("appUrl")
                .contains("https://tenant-a.example.com");

        verify(platformTemplateProvisioningPort).provision(plan.getTemplates(), plan.getTemplateFields());
    }

    @Test
    void applicationFailureStopsTemplateProvisioning() {
        TenantBootstrapPlan plan = new TenantBootstrapPlanLoader(new TenantBootstrapTemplateCache(), nullRepo()).load();
        org.mockito.Mockito.doThrow(new IllegalStateException("application initialization failed"))
                .when(applicationService).provision(org.mockito.ArgumentMatchers.any(ApplicationSaveDTO.class));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> applier.apply(new TenantInfo(), plan))
                .isInstanceOf(IllegalStateException.class);
        org.mockito.Mockito.verifyNoInteractions(platformTemplateProvisioningPort);
    }

    private TenantBootstrapTemplateRepository nullRepo() {
        TenantBootstrapTemplateRepository repository = org.mockito.Mockito.mock(TenantBootstrapTemplateRepository.class);
        org.mockito.Mockito.when(repository.findActiveByCode(org.mockito.ArgumentMatchers.anyString())).thenReturn(null);
        return repository;
    }
}
