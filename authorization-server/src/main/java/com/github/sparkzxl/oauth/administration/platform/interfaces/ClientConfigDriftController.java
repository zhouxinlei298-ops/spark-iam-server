package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftApplyRequest;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftApplyResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftPlan;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftRequest;
import com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftScanResult;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.platform.application.service.ClientConfigDriftApplicationService;
import com.github.sparkzxl.core.util.ArgumentAssert;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 客户端配置漂移体检与一次性修复 HTTP 接口
 * </p>
 * <p>
 * 仅平台管理员可调用（沿用 {@code /admin/platform/**} 的既有拦截约定）。接口不接受前端传入的域名：
 * {@code plan}/{@code apply} 只接受「要修的漂移类别」与计划指纹。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@ResponseResult
@RestController
@RequestMapping("/admin/platform/client-config-drift")
@Api(tags = {"客户端配置漂移体检"})
public class ClientConfigDriftController {

    private final ClientConfigDriftApplicationService applicationService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 创建客户端配置漂移 HTTP 接口
     *
     * @param applicationService 应用服务
     */
    public ClientConfigDriftController(ClientConfigDriftApplicationService applicationService,
                                       SensitiveOperationGuardPort sensitiveOperationGuard) {
        this.applicationService = applicationService;
        this.sensitiveOperationGuard = sensitiveOperationGuard;
    }

    /**
     * 跨租户只读体检
     *
     * @return 逐行判定明细与汇总计数
     */
    @ApiOperation(value = "客户端配置漂移体检", httpMethod = "POST", response = ClientConfigDriftScanResult.class)
    @HttpRequestLog(value = "客户端配置漂移体检")
    @PostMapping("/scan")
    public ClientConfigDriftScanResult scan() {
        return applicationService.scan();
    }

    /**
     * 生成 dry-run 修复计划
     *
     * @param request 要修的漂移类别
     * @return 逐行变更清单与计划指纹
     */
    @ApiOperation(value = "生成漂移修复计划", httpMethod = "POST", response = ClientConfigDriftPlan.class)
    @HttpRequestLog(value = "生成漂移修复计划")
    @PostMapping("/plan")
    public ClientConfigDriftPlan plan(@RequestBody(required = false) ClientConfigDriftRequest request) {
        return applicationService.plan(request);
    }

    /**
     * 按计划指纹执行修复
     *
     * @param request 计划指纹与类别
     * @return 逐行执行结果
     */
    @ApiOperation(value = "执行漂移修复", httpMethod = "POST", response = ClientConfigDriftApplyResult.class)
    @HttpRequestLog(value = "执行漂移修复")
    @PostMapping("/apply")
    @SensitiveOperationGuarded("CLIENT_CONFIG_DRIFT_APPLY")
    @AdminPermission("platform:admin")
    public ClientConfigDriftApplyResult apply(@Validated @RequestBody ClientConfigDriftApplyRequest request) {
        // 廉价校验前置：fingerprint 非空在证据消费前确认；指纹一致性（环境变化即拒绝）在服务内（消费后失败=重新验证，已记录）。
        ArgumentAssert.notBlank(request.getFingerprint(), "fingerprint 不能为空");
        String categories = request.getCategories() == null ? ""
                : request.getCategories().stream().sorted().collect(java.util.stream.Collectors.joining(","));
        java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
        params.put("fingerprint", request.getFingerprint());
        params.put("categories", categories);
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.CLIENT_CONFIG_DRIFT_APPLY, request.getFingerprint(), params);
        return sensitiveOperationGuard.executeAndReport(ticket, () -> applicationService.apply(request));
    }
}
