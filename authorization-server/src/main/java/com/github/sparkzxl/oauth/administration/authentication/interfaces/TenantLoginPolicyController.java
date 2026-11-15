package com.github.sparkzxl.oauth.administration.authentication.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantLoginPolicyOptionsVO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantLoginPolicySaveCommand;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantLoginPolicyView;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantLoginPolicyApplicationService;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;

/**
 * <p>
 * 租户登录策略管理 HTTP 接口
 * </p>
 * <p>
 * 接口层只负责受信任租户上下文提取、HTTP 绑定和调用应用服务；策略校验与保存由应用层完成。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:26:00
 */
@ResponseResult
@RestController
@RequestMapping("/admin/platform/tenant-login-policy")
@Api(tags = {"租户登录策略"})
public class TenantLoginPolicyController {

    private final TenantLoginPolicyApplicationService applicationService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 创建租户登录策略管理 HTTP 接口
     *
     * @param applicationService      租户登录策略应用服务
     * @param sensitiveOperationGuard 敏感操作执行守卫参数
     * @param currentTenantProvider   当前请求租户读取端口
     */
    public TenantLoginPolicyController(TenantLoginPolicyApplicationService applicationService,
                                       SensitiveOperationGuardPort sensitiveOperationGuard,
                                       CurrentTenantProvider currentTenantProvider) {
        this.applicationService = applicationService;
        this.sensitiveOperationGuard = sensitiveOperationGuard;
        this.currentTenantProvider = currentTenantProvider;
    }

    /**
     * 查询当前租户登录策略
     *
     * @return 策略展示数据
     */
    @GetMapping("/current")
    public TenantLoginPolicyView getCurrent() {
        return applicationService.current(currentTenant());
    }

    /**
     * 查询当前租户登录策略可选项目录
     *
     * @return 注册模式、登录方式、验证方式与公开注册用户类型目录
     */
    @ApiOperation(value = "查询登录策略可选项目录", httpMethod = "GET", response = TenantLoginPolicyOptionsVO.class)
    @GetMapping("/options")
    public TenantLoginPolicyOptionsVO options() {
        return TenantLoginPolicyOptionsVO.catalog(currentTenant());
    }

    /**
     * 保存当前租户登录策略
     *
     * @param command 策略修改命令
     * @return 保存成功时返回 {@code true}
     * @throws IllegalArgumentException 字段或策略值无效时抛出
     * @throws IllegalStateException    策略版本冲突时抛出
     */
    @PostMapping("/current")
    @SensitiveOperationGuarded(SensitiveOperationGuardPort.TENANT_POLICY_WRITE)
    @AdminPermission("platform:admin")
    @HttpRequestLog("保存租户登录策略")
    public boolean saveCurrent(@RequestBody TenantLoginPolicySaveCommand command) {
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.TENANT_POLICY_WRITE, "current",
                Collections.singletonMap("id", "current"));
        return sensitiveOperationGuard.executeAndReport(ticket, () -> applicationService.saveCurrent(currentTenant(), command));
    }

    /**
     * 读取受信任请求上下文中的租户 ID
     *
     * @return 租户 ID
     * @throws SecurityException 租户上下文缺失时抛出
     */
    private String currentTenant() {
        String tenant = currentTenantProvider.currentTenantId();
        if (StringUtils.isBlank(tenant)) {
            throw new SecurityException("缺少受信任租户上下文");
        }
        return tenant;
    }
}
