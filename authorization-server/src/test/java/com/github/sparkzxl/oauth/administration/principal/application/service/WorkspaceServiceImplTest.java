package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventType;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretStatusStatsVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientSecretService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.MenuRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.ResourceRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationResourceRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceOverviewVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceVO.AuthSecurityStatsVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceWelcomeVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseCaRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PositionRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DatasourceConfigRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DictCategoryRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.LoginLogRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.ParameterRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderTemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.WorkOrderTemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.LoginLog;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialUserRepository;
import com.github.sparkzxl.oauth.administration.shared.contract.telemetry.AuthorizationServerEventStatsQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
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
    @Mock
    private AuthorizationServerEventStatsQuery authorizationServerEventStatsQuery;
    @Mock
    private ApplicationClientSecretService applicationClientSecretService;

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
        verifyNoInteractions(loginLogRepository, workOrderRepository,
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
        verifyNoInteractions(loginLogRepository, applicationClientRepository,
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
        when(enterpriseCaRepository.count()).thenReturn(23L);
        when(workOrderTemplateRepository.count()).thenReturn(24L);
        when(workOrderTemplateFieldRepository.count()).thenReturn(25L);
        when(resourceRepository.count()).thenReturn(26L);
        when(dictCategoryRepository.count()).thenReturn(27L);
        when(parameterRepository.count()).thenReturn(28L);
        when(datasourceConfigRepository.count()).thenReturn(29L);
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

    @Test
    void getAuthSecurityStatsAggregatesTodayEventsAndClientSecretStatus() {
        Map<AuthorizationServerEventType, Long> counts = new EnumMap<>(AuthorizationServerEventType.class);
        counts.put(AuthorizationServerEventType.AUTHORIZATION, 45L);
        counts.put(AuthorizationServerEventType.TOKEN_ISSUED, 30L);
        counts.put(AuthorizationServerEventType.TOKEN_REFRESHED, 15L);
        counts.put(AuthorizationServerEventType.TOKEN_REVOKED, 3L);
        counts.put(AuthorizationServerEventType.REFRESH_TOKEN_REPLAY, 1L);
        counts.put(AuthorizationServerEventType.VERIFICATION_FAILURE, 2L);
        counts.put(AuthorizationServerEventType.CLIENT_AUTHENTICATION_FAILURE, 4L);
        when(authorizationServerEventStatsQuery.countSince(any())).thenReturn(counts);
        when(applicationClientSecretService.getStatusStats(Duration.ofDays(30)))
                .thenReturn(new ApplicationClientSecretStatusStatsVO(10L, 1L, 1L));

        AuthSecurityStatsVO result = workspaceService.getAuthSecurityStats();

        assertThat(result.getTodayAuthorizationCount()).isEqualTo(45L);
        assertThat(result.getTodayTokenIssuedCount()).isEqualTo(30L);
        assertThat(result.getTodayTokenRefreshedCount()).isEqualTo(15L);
        assertThat(result.getTodayTokenRevokedCount()).isEqualTo(3L);
        assertThat(result.getTodayRefreshTokenReplayCount()).isEqualTo(1L);
        assertThat(result.getTodayVerificationFailureCount()).isEqualTo(2L);
        assertThat(result.getTodayClientAuthenticationFailureCount()).isEqualTo(4L);
        // 安全事件 = 刷新令牌重放 + 附加验证失败 + 客户端认证失败
        assertThat(result.getTodaySecurityEventCount()).isEqualTo(7L);
        assertThat(result.getActiveClientSecretCount()).isEqualTo(10L);
        assertThat(result.getExpiringClientSecretCount()).isEqualTo(1L);
        assertThat(result.getExpiredClientSecretCount()).isEqualTo(1L);
        // 只统计今天零点以来的授权事件；临近到期窗口与到期提醒的 T-30 对齐
        verify(authorizationServerEventStatsQuery).countSince(LocalDate.now().atStartOfDay());
        verifyNoInteractions(loginLogRepository, passwordBlockRepository, userRepository);
    }

    @Test
    void getAuthSecurityStatsReturnsZerosWhenNothingHappenedToday() {
        when(authorizationServerEventStatsQuery.countSince(any()))
                .thenReturn(new EnumMap<>(AuthorizationServerEventType.class));
        when(applicationClientSecretService.getStatusStats(Duration.ofDays(30)))
                .thenReturn(new ApplicationClientSecretStatusStatsVO(0L, 0L, 0L));

        AuthSecurityStatsVO result = workspaceService.getAuthSecurityStats();

        assertThat(result.getTodayAuthorizationCount()).isZero();
        assertThat(result.getTodaySecurityEventCount()).isZero();
        assertThat(result.getActiveClientSecretCount()).isZero();
        assertThat(result.getExpiringClientSecretCount()).isZero();
        assertThat(result.getExpiredClientSecretCount()).isZero();
    }

    private LoginLog loginLog(LocalDate date, Boolean status) {
        LoginLog loginLog = new LoginLog();
        loginLog.setLoginDate(LocalDateTime.of(date, java.time.LocalTime.NOON));
        loginLog.setStatus(status);
        return loginLog;
    }
}
