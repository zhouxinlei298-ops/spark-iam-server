package com.github.sparkzxl.oauth.administration.principal.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import com.github.sparkzxl.oauth.administration.principal.application.service.WorkspaceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Workspace控制器。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/workspace")
@Api(tags = {"工作台管理"})
@RequiredArgsConstructor
public class WorkspaceController {

    private final WorkspaceService workspaceService;

    /**
     * 获取数量。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "工作台统计查询", httpMethod = "GET", response = WorkspaceVO.class)
    @HttpRequestLog(value = "工作台统计查询")
    @GetMapping("/count")
    public WorkspaceVO getCount() {
        return workspaceService.getCount();
    }

    /**
     * 获取Welcome。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "欢迎页统计查询", httpMethod = "GET", response = WorkspaceWelcomeVO.class)
    @HttpRequestLog(value = "欢迎页统计查询")
    @GetMapping("/welcome")
    public WorkspaceWelcomeVO getWelcome() {
        return workspaceService.getWelcome();
    }

    /**
     * 获取Overview。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "工作台首屏概览查询", httpMethod = "GET", response = WorkspaceOverviewVO.class)
    @HttpRequestLog(value = "工作台首屏概览查询")
    @GetMapping("/overview")
    public WorkspaceOverviewVO getOverview() {
        return workspaceService.getOverview();
    }

    /**
     * 获取认证访问统计。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "工作台认证接入统计查询", httpMethod = "GET", response = AuthAccessStatsVO.class)
    @HttpRequestLog(value = "工作台认证接入统计查询")
    @GetMapping("/auth-access")
    public AuthAccessStatsVO getAuthAccessStats() {
        return workspaceService.getAuthAccessStats();
    }

    /**
     * 获取安全统计。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "工作台安全态势统计查询", httpMethod = "GET", response = SecurityStatsVO.class)
    @HttpRequestLog(value = "工作台安全态势统计查询")
    @GetMapping("/security")
    public SecurityStatsVO getSecurityStats() {
        return workspaceService.getSecurityStats();
    }

    /**
     * 获取组织统计。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "工作台组织人事统计查询", httpMethod = "GET", response = OrganizationStatsVO.class)
    @HttpRequestLog(value = "工作台组织人事统计查询")
    @GetMapping("/organization")
    public OrganizationStatsVO getOrganizationStats() {
        return workspaceService.getOrganizationStats();
    }

    /**
     * 获取企业统计。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "工作台企业认证统计查询", httpMethod = "GET", response = EnterpriseStatsVO.class)
    @HttpRequestLog(value = "工作台企业认证统计查询")
    @GetMapping("/enterprise")
    public EnterpriseStatsVO getEnterpriseStats() {
        return workspaceService.getEnterpriseStats();
    }

    /**
     * 获取工单排序统计。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "工作台工单执行统计查询", httpMethod = "GET", response = WorkOrderStatsVO.class)
    @HttpRequestLog(value = "工作台工单执行统计查询")
    @GetMapping("/work-order")
    public WorkOrderStatsVO getWorkOrderStats() {
        return workspaceService.getWorkOrderStats();
    }

    /**
     * 获取System统计。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "工作台系统配置统计查询", httpMethod = "GET", response = SystemStatsVO.class)
    @HttpRequestLog(value = "工作台系统配置统计查询")
    @GetMapping("/system")
    public SystemStatsVO getSystemStats() {
        return workspaceService.getSystemStats();
    }

    /**
     * 获取Dashboard。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "工作台完整统计查询", httpMethod = "GET", response = WorkspaceVO.class)
    @HttpRequestLog(value = "工作台完整统计查询")
    @GetMapping("/dashboard")
    public WorkspaceVO getDashboard() {
        return workspaceService.getDashboard();
    }

    /**
     * 获取认证与安全统计。
     *
     * @return 结果对象
     */
    @ApiOperation(value = "工作台认证与安全统计查询", httpMethod = "GET", response = AuthSecurityStatsVO.class)
    @HttpRequestLog(value = "工作台认证与安全统计查询")
    @GetMapping("/auth-security")
    public AuthSecurityStatsVO getAuthSecurityStats() {
        return workspaceService.getAuthSecurityStats();
    }

}
