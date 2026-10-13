package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import org.apollo.oauth.administration.access.domain.repository.MenuRepository;
import org.apollo.oauth.administration.access.domain.repository.ResourceRepository;
import org.apollo.oauth.administration.access.domain.repository.RoleRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientScopeRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationResourceRepository;
import org.apollo.oauth.administration.identity.domain.repository.PasswordBlockRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserGroupRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.organization.application.model.WorkspaceOverviewVO;
import org.apollo.oauth.administration.organization.application.model.WorkspaceVO;
import org.apollo.oauth.administration.organization.application.model.WorkspaceWelcomeVO;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseAuthRepository;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseCaRepository;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseQualificationRepository;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseRepository;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseSubjectRepository;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationGroupRepository;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationRepository;
import org.apollo.oauth.administration.organization.domain.repository.PositionRepository;
import org.apollo.oauth.administration.organization.domain.repository.StationGroupRepository;
import org.apollo.oauth.administration.organization.domain.repository.StationRepository;
import org.apollo.oauth.administration.platform.domain.repository.DatasourceConfigRepository;
import org.apollo.oauth.administration.platform.domain.repository.DictCategoryRepository;
import org.apollo.oauth.administration.platform.domain.repository.LoginLogRepository;
import org.apollo.oauth.administration.platform.domain.repository.ParameterRepository;
import org.apollo.oauth.administration.platform.domain.repository.WorkOrderRepository;
import org.apollo.oauth.administration.platform.domain.repository.WorkOrderTemplateFieldRepository;
import org.apollo.oauth.administration.platform.domain.repository.WorkOrderTemplateRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.LoginLog;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialProviderRepository;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Workspace服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class WorkspaceServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private MenuRepository menuRepository;
    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private ApplicationClientRepository applicationClientRepository;
    @Mock
    private ApplicationClientScopeRepository applicationClientScopeRepository;
    @Mock
    private ApplicationResourceRepository applicationResourceRepository;
    @Mock
    private SocialProviderRepository socialProviderRepository;
    @Mock
    private SocialUserRepository socialUserRepository;
    @Mock
    private LoginLogRepository loginLogRepository;
    @Mock
    private PasswordBlockRepository passwordBlockRepository;
    @Mock
    private PositionRepository positionRepository;
    @Mock
    private StationRepository stationRepository;
    @Mock
    private UserGroupRepository userGroupRepository;
    @Mock
    private OrganizationGroupRepository organizationGroupRepository;
    @Mock
    private StationGroupRepository stationGroupRepository;
    @Mock
    private EnterpriseRepository enterpriseRepository;
    @Mock
    private EnterpriseAuthRepository enterpriseAuthRepository;
    @Mock
    private EnterpriseSubjectRepository enterpriseSubjectRepository;
    @Mock
    private EnterpriseQualificationRepository enterpriseQualificationRepository;
    @Mock
    private EnterpriseCaRepository enterpriseCaRepository;
    @Mock
    private WorkOrderRepository workOrderRepository;
    @Mock
    private WorkOrderTemplateRepository workOrderTemplateRepository;
    @Mock
    private WorkOrderTemplateFieldRepository workOrderTemplateFieldRepository;
    @Mock
    private ResourceRepository resourceRepository;
    @Mock
    private DictCategoryRepository dictCategoryRepository;
    @Mock
    private ParameterRepository parameterRepository;
    @Mock
    private DatasourceConfigRepository datasourceConfigRepository;

    @InjectMocks
    private WorkspaceServiceImpl workspaceService;

    @Test
    void getWelcomeReturnsLightweightWelcomeStatisticsOnly() {
        when(userRepository.count()).thenReturn(10L);
        when(organizationRepository.count()).thenReturn(3L);
        when(applicationRepository.count()).thenReturn(5L);
        when(roleRepository.count()).thenReturn(4L);

        WorkspaceWelcomeVO result = workspaceService.getWelcome();

        assertThat(result.getUserCount()).isEqualTo(10L);
        assertThat(result.getOrganizationCount()).isEqualTo(3L);
        assertThat(result.getApplicationCount()).isEqualTo(5L);
        assertThat(result.getRoleCount()).isEqualTo(4L);
        verifyNoInteractions(loginLogRepository, enterpriseAuthRepository, workOrderRepository,
                workOrderTemplateRepository, workOrderTemplateFieldRepository, resourceRepository,
                dictCategoryRepository, parameterRepository, datasourceConfigRepository);
    }

    @Test
    void getOverviewReturnsFirstScreenStatisticsOnly() {
        when(userRepository.count()).thenReturn(10L);
        when(organizationRepository.count()).thenReturn(3L);
        when(applicationRepository.count()).thenReturn(5L);
        when(roleRepository.count()).thenReturn(4L);

        WorkspaceOverviewVO result = workspaceService.getOverview();

        assertThat(result.getUserCount()).isEqualTo(10L);
        assertThat(result.getOrganizationCount()).isEqualTo(3L);
        assertThat(result.getApplicationCount()).isEqualTo(5L);
        assertThat(result.getRoleCount()).isEqualTo(4L);
        verifyNoInteractions(loginLogRepository, applicationClientRepository, enterpriseAuthRepository,
                workOrderRepository, menuRepository, resourceRepository);
    }

    @Test
    void getCountReturnsCompleteWorkspaceStatistics() {
        when(userRepository.count()).thenReturn(10L);
        when(roleRepository.count()).thenReturn(4L);
        when(menuRepository.count()).thenReturn(12L);
        when(organizationRepository.count()).thenReturn(3L);
        when(applicationRepository.count()).thenReturn(5L);
        when(applicationClientRepository.count()).thenReturn(6L);
        when(applicationClientScopeRepository.count()).thenReturn(7L);
        when(applicationResourceRepository.count()).thenReturn(8L);
        when(socialProviderRepository.count()).thenReturn(2L);
        when(socialUserRepository.count()).thenReturn(11L);
        when(passwordBlockRepository.count()).thenReturn(14L);
        when(positionRepository.count()).thenReturn(15L);
        when(stationRepository.count()).thenReturn(16L);
        when(userGroupRepository.count()).thenReturn(17L);
        when(organizationGroupRepository.count()).thenReturn(18L);
        when(stationGroupRepository.count()).thenReturn(19L);
        when(enterpriseRepository.count()).thenReturn(20L);
        when(enterpriseSubjectRepository.count()).thenReturn(21L);
        when(enterpriseQualificationRepository.count()).thenReturn(22L);
        when(enterpriseCaRepository.count()).thenReturn(23L);
        when(workOrderTemplateRepository.count()).thenReturn(24L);
        when(workOrderTemplateFieldRepository.count()).thenReturn(25L);
        when(resourceRepository.count()).thenReturn(26L);
        when(dictCategoryRepository.count()).thenReturn(27L);
        when(parameterRepository.count()).thenReturn(28L);
        when(datasourceConfigRepository.count()).thenReturn(29L);
        when(enterpriseAuthRepository.count(any(Wrapper.class))).thenReturn(30L, 31L, 32L, 33L);
        when(workOrderRepository.count(any(Wrapper.class))).thenReturn(40L, 41L, 42L, 43L);
        when(loginLogRepository.count(any(Wrapper.class))).thenReturn(50L, 51L, 52L, 53L);
        when(loginLogRepository.list(any(Wrapper.class))).thenReturn(Arrays.asList(
                loginLog(LocalDate.now().withDayOfMonth(1), true),
                loginLog(LocalDate.now().withDayOfMonth(1), false),
                loginLog(LocalDate.now().withDayOfMonth(2), true)
        ));

        WorkspaceVO result = workspaceService.getCount();

        assertThat(result.getUserCount()).isEqualTo(10L);
        assertThat(result.getRoleCount()).isEqualTo(4L);
        assertThat(result.getMenuCount()).isEqualTo(12L);
        assertThat(result.getOrganizationCount()).isEqualTo(3L);
        assertThat(result.getAuthAccessStats().getApplicationCount()).isEqualTo(5L);
        assertThat(result.getAuthAccessStats().getApplicationClientCount()).isEqualTo(6L);
        assertThat(result.getAuthAccessStats().getApplicationScopeCount()).isEqualTo(7L);
        assertThat(result.getAuthAccessStats().getApplicationResourceCount()).isEqualTo(8L);
        assertThat(result.getAuthAccessStats().getSocialIdentitySourceCount()).isEqualTo(2L);
        assertThat(result.getAuthAccessStats().getSocialUserCount()).isEqualTo(11L);
        assertThat(result.getSecurityStats().getTodayLoginCount()).isEqualTo(53L);
        assertThat(result.getSecurityStats().getMonthLoginCount()).isEqualTo(50L);
        assertThat(result.getSecurityStats().getMonthSuccessLoginCount()).isEqualTo(51L);
        assertThat(result.getSecurityStats().getMonthFailedLoginCount()).isEqualTo(52L);
        assertThat(result.getSecurityStats().getPasswordBlockCount()).isEqualTo(14L);
        assertThat(result.getSecurityStats().getMonthLoginTrend()).isNotEmpty();
        assertThat(result.getSecurityStats().getMonthLoginTrend().get(0).getTotalCount()).isEqualTo(2L);
        assertThat(result.getOrganizationStats().getPositionCount()).isEqualTo(15L);
        assertThat(result.getOrganizationStats().getStationCount()).isEqualTo(16L);
        assertThat(result.getOrganizationStats().getUserGroupCount()).isEqualTo(17L);
        assertThat(result.getOrganizationStats().getOrganizationGroupCount()).isEqualTo(18L);
        assertThat(result.getOrganizationStats().getStationGroupCount()).isEqualTo(19L);
        assertThat(result.getEnterpriseStats().getEnterpriseCount()).isEqualTo(20L);
        assertThat(result.getEnterpriseStats().getEnterpriseAuthCount()).isEqualTo(30L);
        assertThat(result.getEnterpriseStats().getEnterpriseAuthPassedCount()).isEqualTo(31L);
        assertThat(result.getEnterpriseStats().getEnterpriseAuthPendingCount()).isEqualTo(32L);
        assertThat(result.getEnterpriseStats().getEnterpriseAuthFailedCount()).isEqualTo(33L);
        assertThat(result.getEnterpriseStats().getEnterpriseSubjectCount()).isEqualTo(21L);
        assertThat(result.getEnterpriseStats().getEnterpriseQualificationCount()).isEqualTo(22L);
        assertThat(result.getEnterpriseStats().getEnterpriseCaCount()).isEqualTo(23L);
        assertThat(result.getWorkOrderStats().getWorkOrderCount()).isEqualTo(40L);
        assertThat(result.getWorkOrderStats().getPendingWorkOrderCount()).isEqualTo(41L);
        assertThat(result.getWorkOrderStats().getSuccessWorkOrderCount()).isEqualTo(42L);
        assertThat(result.getWorkOrderStats().getFailedWorkOrderCount()).isEqualTo(43L);
        assertThat(result.getWorkOrderStats().getWorkOrderTemplateCount()).isEqualTo(24L);
        assertThat(result.getWorkOrderStats().getWorkOrderTemplateFieldCount()).isEqualTo(25L);
        assertThat(result.getSystemStats().getResourceCount()).isEqualTo(26L);
        assertThat(result.getSystemStats().getDictCategoryCount()).isEqualTo(27L);
        assertThat(result.getSystemStats().getParameterCount()).isEqualTo(28L);
        assertThat(result.getSystemStats().getDatasourceCount()).isEqualTo(29L);
    }

    private LoginLog loginLog(LocalDate date, Boolean status) {
        LoginLog loginLog = new LoginLog();
        loginLog.setLoginDate(LocalDateTime.of(date, java.time.LocalTime.NOON));
        loginLog.setStatus(status);
        return loginLog;
    }
}
