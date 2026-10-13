package org.apollo.oauth.administration.platform.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.apollo.oauth.administration.platform.application.model.ClientConfigDriftApplyRequest;
import org.apollo.oauth.administration.platform.application.model.ClientConfigDriftApplyResult;
import org.apollo.oauth.administration.platform.application.model.ClientConfigDriftPlan;
import org.apollo.oauth.administration.platform.application.model.ClientConfigDriftRequest;
import org.apollo.oauth.administration.platform.application.model.ClientConfigDriftScanResult;
import org.apollo.oauth.administration.platform.application.service.ClientConfigDriftApplicationService;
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

    /**
     * 创建客户端配置漂移 HTTP 接口
     *
     * @param applicationService 应用服务
     */
    public ClientConfigDriftController(ClientConfigDriftApplicationService applicationService) {
        this.applicationService = applicationService;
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
    public ClientConfigDriftApplyResult apply(@Validated @RequestBody ClientConfigDriftApplyRequest request) {
        return applicationService.apply(request);
    }
}
