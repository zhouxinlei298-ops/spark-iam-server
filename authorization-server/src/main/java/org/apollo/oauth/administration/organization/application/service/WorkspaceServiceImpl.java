package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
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
import org.apollo.oauth.administration.organization.application.model.WorkspaceVO.AuthAccessStatsVO;
import org.apollo.oauth.administration.organization.application.model.WorkspaceVO.EnterpriseStatsVO;
import org.apollo.oauth.administration.organization.application.model.WorkspaceVO.OrganizationStatsVO;
import org.apollo.oauth.administration.organization.application.model.WorkspaceVO.SecurityStatsVO;
import org.apollo.oauth.administration.organization.application.model.WorkspaceVO.SystemStatsVO;
import org.apollo.oauth.administration.organization.application.model.WorkspaceVO.WorkOrderStatsVO;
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
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseAuth;
import org.apollo.oauth.administration.platform.domain.repository.DatasourceConfigRepository;
import org.apollo.oauth.administration.platform.domain.repository.DictCategoryRepository;
import org.apollo.oauth.administration.platform.domain.repository.LoginLogRepository;
import org.apollo.oauth.administration.platform.domain.repository.ParameterRepository;
import org.apollo.oauth.administration.platform.domain.repository.WorkOrderRepository;
import org.apollo.oauth.administration.platform.domain.repository.WorkOrderTemplateFieldRepository;
import org.apollo.oauth.administration.platform.domain.repository.WorkOrderTemplateRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.LoginLog;
import org.apollo.oauth.administration.platform.infrastructure.entity.WorkOrder;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialProviderRepository;
import org.apollo.oauth.administration.sociallogin.domain.repository.SocialUserRepository;
import org.springframework.stereotype.Service;

/**
 * 工作台 服务实现类
 *
 * @author zhouxinlei
 * @since 2024-04-16 10:20:22
 */
@Service
@RequiredArgsConstructor
public class WorkspaceServiceImpl implements WorkspaceService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final MenuRepository menuRepository;
    private final OrganizationRepository organizationRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationClientRepository applicationClientRepository;
    private final ApplicationClientScopeRepository applicationClientScopeRepository;
    private final ApplicationResourceRepository applicationResourceRepository;
    private final SocialProviderRepository socialProviderRepository;
    private final SocialUserRepository socialUserRepository;
    private final LoginLogRepository loginLogRepository;
    private final PasswordBlockRepository passwordBlockRepository;
    private final PositionRepository positionRepository;
    private final StationRepository stationRepository;
    private final UserGroupRepository userGroupRepository;
    private final OrganizationGroupRepository organizationGroupRepository;
    private final StationGroupRepository stationGroupRepository;
    private final EnterpriseRepository enterpriseRepository;
    private final EnterpriseAuthRepository enterpriseAuthRepository;
    private final EnterpriseSubjectRepository enterpriseSubjectRepository;
    private final EnterpriseQualificationRepository enterpriseQualificationRepository;
    private final EnterpriseCaRepository enterpriseCaRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderTemplateRepository workOrderTemplateRepository;
    private final WorkOrderTemplateFieldRepository workOrderTemplateFieldRepository;
    private final ResourceRepository resourceRepository;
    private final DictCategoryRepository dictCategoryRepository;
    private final ParameterRepository parameterRepository;
    private final DatasourceConfigRepository datasourceConfigRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public WorkspaceVO getCount() {
        return getDashboard();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public WorkspaceWelcomeVO getWelcome() {
        WorkspaceOverviewVO overview = getOverview();
        return new WorkspaceWelcomeVO()
                .setUserCount(overview.getUserCount())
                .setOrganizationCount(overview.getOrganizationCount())
                .setApplicationCount(overview.getApplicationCount())
                .setRoleCount(overview.getRoleCount());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public WorkspaceOverviewVO getOverview() {
        return new WorkspaceOverviewVO()
                .setUserCount(userRepository.count())
                .setOrganizationCount(organizationRepository.count())
                .setApplicationCount(applicationRepository.count())
                .setRoleCount(roleRepository.count());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public WorkspaceVO getDashboard() {
        OrganizationStatsVO organizationStats = getOrganizationStats();
        SystemStatsVO systemStats = getSystemStats();
        return new WorkspaceVO()
                .setUserCount(organizationStats.getUserCount())
                .setRoleCount(organizationStats.getRoleCount())
                .setMenuCount(systemStats.getMenuCount())
                .setOrganizationCount(organizationStats.getOrganizationCount())
                .setAuthAccessStats(getAuthAccessStats())
                .setSecurityStats(getSecurityStats())
                .setOrganizationStats(organizationStats)
                .setEnterpriseStats(getEnterpriseStats())
                .setWorkOrderStats(getWorkOrderStats())
                .setSystemStats(systemStats);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthAccessStatsVO getAuthAccessStats() {
        return new AuthAccessStatsVO()
                .setApplicationCount(applicationRepository.count())
                .setApplicationClientCount(applicationClientRepository.count())
                .setApplicationScopeCount(applicationClientScopeRepository.count())
                .setApplicationResourceCount(applicationResourceRepository.count())
                .setSocialIdentitySourceCount(socialProviderRepository.count())
                .setSocialUserCount(socialUserRepository.count());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SecurityStatsVO getSecurityStats() {
        LocalDate today = LocalDate.now();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime tomorrowStart = today.plusDays(1).atStartOfDay();
        YearMonth currentMonth = YearMonth.from(today);
        LocalDateTime monthStart = currentMonth.atDay(1).atStartOfDay();
        LocalDateTime monthEnd = today.atTime(LocalTime.MAX);

        long monthLoginCount = loginLogRepository.count(loginLogBetween(monthStart, monthEnd));
        long monthSuccessLoginCount = loginLogRepository.count(loginLogBetween(monthStart, monthEnd).eq(LoginLog::getStatus, Boolean.TRUE));
        long monthFailedLoginCount = loginLogRepository.count(loginLogBetween(monthStart, monthEnd).eq(LoginLog::getStatus, Boolean.FALSE));

        return new SecurityStatsVO()
                .setTodayLoginCount(loginLogRepository.count(loginLogBetween(todayStart, tomorrowStart)))
                .setMonthLoginCount(monthLoginCount)
                .setMonthSuccessLoginCount(monthSuccessLoginCount)
                .setMonthFailedLoginCount(monthFailedLoginCount)
                .setMonthLoginSuccessRate(successRate(monthLoginCount, monthSuccessLoginCount))
                .setPasswordBlockCount(passwordBlockRepository.count())
                .setMonthLoginTrend(buildMonthLoginTrend(monthStart, monthEnd));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationStatsVO getOrganizationStats() {
        long userCount = userRepository.count();
        long roleCount = roleRepository.count();
        long organizationCount = organizationRepository.count();
        return new OrganizationStatsVO()
                .setUserCount(userCount)
                .setOrganizationCount(organizationCount)
                .setRoleCount(roleCount)
                .setPositionCount(positionRepository.count())
                .setStationCount(stationRepository.count())
                .setUserGroupCount(userGroupRepository.count())
                .setOrganizationGroupCount(organizationGroupRepository.count())
                .setStationGroupCount(stationGroupRepository.count());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseStatsVO getEnterpriseStats() {
        return new EnterpriseStatsVO()
                .setEnterpriseCount(enterpriseRepository.count())
                .setEnterpriseAuthCount(enterpriseAuthRepository.count(new LambdaQueryWrapper<EnterpriseAuth>()))
                .setEnterpriseAuthPassedCount(enterpriseAuthRepository.count(new LambdaQueryWrapper<EnterpriseAuth>()
                        .eq(EnterpriseAuth::getApplyPass, Boolean.TRUE)))
                .setEnterpriseAuthPendingCount(enterpriseAuthRepository.count(new LambdaQueryWrapper<EnterpriseAuth>()
                        .isNull(EnterpriseAuth::getApplyPass)))
                .setEnterpriseAuthFailedCount(enterpriseAuthRepository.count(new LambdaQueryWrapper<EnterpriseAuth>()
                        .eq(EnterpriseAuth::getApplyPass, Boolean.FALSE)))
                .setEnterpriseSubjectCount(enterpriseSubjectRepository.count())
                .setEnterpriseQualificationCount(enterpriseQualificationRepository.count())
                .setEnterpriseCaCount(enterpriseCaRepository.count());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public WorkOrderStatsVO getWorkOrderStats() {
        return new WorkOrderStatsVO()
                .setWorkOrderCount(workOrderRepository.count(new LambdaQueryWrapper<WorkOrder>()))
                .setPendingWorkOrderCount(workOrderRepository.count(new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getOrderStatus, 0)))
                .setSuccessWorkOrderCount(workOrderRepository.count(new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getOrderStatus, 1)))
                .setFailedWorkOrderCount(workOrderRepository.count(new LambdaQueryWrapper<WorkOrder>()
                        .eq(WorkOrder::getOrderStatus, 2)))
                .setWorkOrderTemplateCount(workOrderTemplateRepository.count())
                .setWorkOrderTemplateFieldCount(workOrderTemplateFieldRepository.count());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SystemStatsVO getSystemStats() {
        return new SystemStatsVO()
                .setMenuCount(menuRepository.count())
                .setResourceCount(resourceRepository.count())
                .setDictCategoryCount(dictCategoryRepository.count())
                .setParameterCount(parameterRepository.count())
                .setDatasourceCount(datasourceConfigRepository.count());
    }

    private List<WorkspaceVO.LoginTrendVO> buildMonthLoginTrend(LocalDateTime monthStart, LocalDateTime monthEnd) {
        List<LoginLog> loginLogs = loginLogRepository.list(loginLogBetween(monthStart, monthEnd));
        Map<LocalDate, LoginTrendAccumulator> trendMap = new TreeMap<>();
        LocalDate startDate = monthStart.toLocalDate();
        LocalDate endDate = monthEnd.toLocalDate();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            trendMap.put(date, new LoginTrendAccumulator(date));
        }
        loginLogs.forEach(loginLog -> {
            if (loginLog.getLoginDate() == null) {
                return;
            }
            LocalDate loginDate = loginLog.getLoginDate().toLocalDate();
            LoginTrendAccumulator accumulator = trendMap.computeIfAbsent(loginDate, LoginTrendAccumulator::new);
            accumulator.add(loginLog);
        });
        return trendMap.values().stream().map(LoginTrendAccumulator::toVO).collect(Collectors.toList());
    }

    private LambdaQueryWrapper<LoginLog> loginLogBetween(LocalDateTime startTime, LocalDateTime endTime) {
        return new LambdaQueryWrapper<LoginLog>().ge(LoginLog::getLoginDate, startTime).lt(LoginLog::getLoginDate, endTime);
    }

    private BigDecimal successRate(long totalCount, long successCount) {
        if (totalCount == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(successCount)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalCount), 2, RoundingMode.HALF_UP);
    }

    /**
     * 登录TrendAccumulator。
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    private static class LoginTrendAccumulator implements Serializable {

        private static final long serialVersionUID = -7812176701822701251L;
        private final LocalDate date;
        private long totalCount;
        private long successCount;
        private long failedCount;

        LoginTrendAccumulator(LocalDate date) {
            this.date = date;
        }

        void add(LoginLog loginLog) {
            totalCount++;
            if (Boolean.TRUE.equals(loginLog.getStatus())) {
                successCount++;
            } else if (Boolean.FALSE.equals(loginLog.getStatus())) {
                failedCount++;
            }
        }

        WorkspaceVO.LoginTrendVO toVO() {
            return new WorkspaceVO.LoginTrendVO()
                    .setDate(date.toString())
                    .setTotalCount(totalCount)
                    .setSuccessCount(successCount)
                    .setFailedCount(failedCount);
        }
    }
}
