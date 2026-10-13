package org.apollo.oauth.administration.platform.application.service;

import org.apollo.oauth.administration.access.application.model.RBACDTO;
import org.apollo.oauth.administration.access.domain.repository.RoleGroupRepository;
import org.apollo.oauth.administration.access.domain.repository.RoleRepository;
import org.apollo.oauth.administration.access.infrastructure.entity.Role;
import org.apollo.oauth.administration.application.application.model.ApplicationSaveDTO;
import org.apollo.oauth.administration.application.application.service.ApplicationService;
import org.apollo.oauth.administration.identity.application.model.UserSaveDTO;
import org.apollo.oauth.administration.identity.application.service.UserService;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationGroupRepository;
import org.apollo.oauth.administration.organization.domain.repository.StationGroupRepository;
import org.apollo.oauth.administration.platform.application.model.TenantAdminBootstrapDTO;
import org.apollo.oauth.administration.platform.application.model.TenantBootstrapApplicationDTO;
import org.apollo.oauth.administration.platform.application.model.TenantBootstrapPlan;
import org.apollo.oauth.administration.platform.application.model.TenantInfoSaveDTO;
import org.apollo.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import org.apollo.oauth.administration.platform.domain.repository.TemplateRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.TemplateField;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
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
    private TemplateRepository templateRepository;
    @Mock
    private TemplateFieldRepository templateFieldRepository;
    @Mock
    private UserService userService;
    @Mock
    private ApplicationService applicationService;

    private TenantBootstrapPlanApplier applier;

    @BeforeEach
    void setUp() {
        applier = new TenantBootstrapPlanApplier(roleRepository, roleGroupRepository, stationGroupRepository,
                organizationGroupRepository, templateRepository, templateFieldRepository, userService,
                applicationService);
    }

    @Test
    void applyMasterRoleAssociationApplicationsAndTemplateFields() {
        TenantInfoSaveDTO request = new TenantInfoSaveDTO()
                .setName("Tenant A")
                .setAdmin(new TenantAdminBootstrapDTO().setUsername("tenant-admin").setPassword(PASSWORD))
                .setApplications(java.util.Arrays.asList(
                        new TenantBootstrapApplicationDTO().setAppType("pc").setAppName("工作台").setRedirectUri("https://tenant-a.example.com/callback")
                                .setLogoutRedirectUri("https://tenant-a.example.com/logout-callback").setAppUrl("https://tenant-a.example.com"),
                        new TenantBootstrapApplicationDTO().setAppType("wap").setAppName("移动入口").setRedirectUri("https://tenant-a.example.com/h5/callback")
                                .setLogoutRedirectUri("https://tenant-a.example.com/h5/logout-callback").setAppUrl("https://tenant-a.example.com/h5")));
        TenantBootstrapPlan plan = new TenantBootstrapPlanService(new TenantBootstrapPlanLoader(
                new TenantBootstrapTemplateCache()), new org.apollo.oauth.administration.shared.contract.application.ApolloClientSpecification()).prepare(request);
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
        verify(applicationService, org.mockito.Mockito.times(2)).save(applicationCaptor.capture());
        assertThat(applicationCaptor.getAllValues()).extracting("appName")
                .containsExactlyInAnyOrder("工作台", "移动入口");
        assertThat(applicationCaptor.getAllValues()).extracting("appUrl")
                .contains("https://tenant-a.example.com", "https://tenant-a.example.com/h5");

        verify(templateFieldRepository).saveBatch(plan.getTemplateFields());
        assertThat(plan.getTemplateFields()).allSatisfy(field -> assertThat(field.getTemplateId())
                .isEqualTo(expectedTemplateId(field.getTemplateCode())));
    }

    private String expectedTemplateId(String templateCode) {
        return "organization".equals(templateCode) ? "724fad03ab6947bf9d4636988814b504"
                : "50a9f059a8ac40d1a584731d8dc9ee7a";
    }


}
