package com.github.sparkzxl.oauth.administration.principal.application.service;


import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceOverviewVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceVO.AuthAccessStatsVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceVO.AuthSecurityStatsVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceVO.EnterpriseStatsVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceVO.OrganizationStatsVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceVO.SecurityStatsVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceVO.SystemStatsVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceVO.WorkOrderStatsVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.WorkspaceWelcomeVO;

/**
 * 工作台服务类
 *
 * @author zhouxinlei
 * @since 2024-04-16 10:19:31
 */
public interface WorkspaceService {

    /**
     * 工作台统计
     *
     * @return HomeVO
     */
    WorkspaceVO getCount();

    /**
     * 欢迎页统计
     *
     * @return WorkspaceWelcomeVO
     */
    WorkspaceWelcomeVO getWelcome();

    /**
     * 工作台首屏概览。
     *
     * @return WorkspaceOverviewVO
     */
    WorkspaceOverviewVO getOverview();

    /**
     * 认证接入统计。
     *
     * @return AuthAccessStatsVO
     */
    AuthAccessStatsVO getAuthAccessStats();

    /**
     * 安全态势统计。
     *
     * @return SecurityStatsVO
     */
    SecurityStatsVO getSecurityStats();

    /**
     * 组织人事统计。
     *
     * @return OrganizationStatsVO
     */
    OrganizationStatsVO getOrganizationStats();

    /**
     * 企业认证统计。
     *
     * @return EnterpriseStatsVO
     */
    EnterpriseStatsVO getEnterpriseStats();

    /**
     * 工单执行统计。
     *
     * @return WorkOrderStatsVO
     */
    WorkOrderStatsVO getWorkOrderStats();

    /**
     * 系统配置统计。
     *
     * @return SystemStatsVO
     */
    SystemStatsVO getSystemStats();

    /**
     * 工作台完整统计
     *
     * @return WorkspaceVO
     */
    WorkspaceVO getDashboard();

    /**
     * 认证与安全统计：今日授权服务器各事件类型的数量，以及客户端密钥的到期状态。
     *
     * @return AuthSecurityStatsVO
     */
    AuthSecurityStatsVO getAuthSecurityStats();

}
