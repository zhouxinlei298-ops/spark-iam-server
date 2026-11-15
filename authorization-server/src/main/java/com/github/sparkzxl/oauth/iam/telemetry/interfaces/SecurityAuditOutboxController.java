package com.github.sparkzxl.oauth.iam.telemetry.interfaces;

import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.SecurityAuditOutboxMetricsVO;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.SecurityAuditOutboxMetricsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 平台安全审计 Outbox 只读观测 API。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@ResponseResult
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/platform/security-audit-outbox")
@IamFeatureEnabled("security-audit")
@Api(tags = {"平台安全审计Outbox观测"})
public class SecurityAuditOutboxController {

    private final SecurityAuditOutboxMetricsService metricsService;

    /**
     * 查询安全审计 Outbox 状态计数快照。
     *
     * @return 仅包含低基数状态计数的只读快照
     */
    @ApiOperation("查询安全审计Outbox状态快照")
    @HttpRequestLog("查询安全审计Outbox状态")
    @GetMapping("/metrics")
    public SecurityAuditOutboxMetricsVO metrics() {
        return metricsService.snapshot();
    }
}
