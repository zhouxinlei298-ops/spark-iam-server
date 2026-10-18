package org.apollo.oauth.iam.telemetry.interfaces;

import org.apollo.oauth.iam.telemetry.application.model.BffTenantSwitchSecurityAuditEventCommand;
import org.apollo.oauth.iam.telemetry.application.service.BffTenantSwitchSecurityAuditIngressService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * BFF 租户切换可靠安全审计 ingress HTTP 适配器。
 * </p>
 *
 * <p>端点仅由部署内 BFF 服务凭据调用，不接收浏览器 Cookie、BFF Session 或 OAuth
 * Bearer Token。调用成功仅表示事件已在本地事务中受理并写入 Outbox。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-16
 */
@RestController
@RequestMapping("/internal/security-audit/events")
@ConditionalOnProperty(prefix = "spark-iam.security-audit",
        name = {"enabled", "bff-tenant-switch-ingress-enabled"}, havingValue = "true")
public class BffTenantSwitchSecurityAuditIngressController {

    private final BffTenantSwitchSecurityAuditIngressService ingressService;

    /**
     * 创建 BFF 审计 ingress 控制器。
     *
     * @param ingressService BFF 审计受理服务
     */
    public BffTenantSwitchSecurityAuditIngressController(BffTenantSwitchSecurityAuditIngressService ingressService) {
        this.ingressService = ingressService;
    }

    /**
     * 受理一条 BFF 租户切换安全审计事件。
     *
     * @param authorization  BFF 服务认证 Header
     * @param idempotencyKey 不可逆 HMAC 幂等键
     * @param command        严格 allowlist 的最小事件命令
     * @return 事件已受理时的 202 空响应
     */
    @PostMapping
    public ResponseEntity<Void> accept(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                                       @RequestHeader("Idempotency-Key") String idempotencyKey,
                                       @RequestBody BffTenantSwitchSecurityAuditEventCommand command) {
        try {
            ingressService.accept(authorization, idempotencyKey, command);
            return ResponseEntity.status(HttpStatus.ACCEPTED).cacheControl(CacheControl.noStore()).build();
        } catch (SecurityException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }
    }
}
