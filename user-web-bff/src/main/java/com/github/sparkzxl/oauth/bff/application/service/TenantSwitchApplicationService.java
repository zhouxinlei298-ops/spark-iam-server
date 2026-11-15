package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.bff.domain.policy.BffTenantSwitchDenialReason;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.BffTenantSwitchSecurityAuditIngress;
import com.github.sparkzxl.oauth.bff.infrastructure.sensitiveoperation.SensitiveOperationInvalidationClient;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * 租户切换应用服务。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
@Slf4j
public class TenantSwitchApplicationService {

    private final BffSessionStore bffSessionStore;
    private final BffTenantSwitchSecurityAuditIngress auditIngress;
    private final SensitiveOperationInvalidationClient sensitiveOperationInvalidationClient;
    private final BffResponseAssembler responseAssembler;
    private final BffTenantSwitchPolicy tenantSwitchPolicy;

    /**
     * TenantSwitchApplicationService构造器。
     *
     * @param bffSessionStore      BFF会话存储参数
     * @param auditIngressProvider 审计入口提供方参数
     * @param invalidationClient   敏感操作作废客户端参数；{@code null} 表示未装配
     * @param responseAssembler    响应Assembler参数
     */
    public TenantSwitchApplicationService(BffSessionStore bffSessionStore,
                                          ObjectProvider<BffTenantSwitchSecurityAuditIngress> auditIngressProvider,
                                          SensitiveOperationInvalidationClient invalidationClient,
                                          BffResponseAssembler responseAssembler) {
        this.bffSessionStore = bffSessionStore;
        BffTenantSwitchSecurityAuditIngress ingress = auditIngressProvider == null
                ? null : auditIngressProvider.getIfAvailable();
        this.auditIngress = ingress == null ? BffTenantSwitchSecurityAuditIngress.NO_OP : ingress;
        this.sensitiveOperationInvalidationClient = invalidationClient;
        this.responseAssembler = responseAssembler;
        this.tenantSwitchPolicy = new BffTenantSwitchPolicy();
    }

    /**
     * 变更租户。
     *
     * @param session  会话参数
     * @param tenantId 租户ID
     * @return 处理结果
     */
    public ResponseEntity<Void> changeTenant(BffSession session, String tenantId) {
        String normalizedTenantId = BffResponseAssembler.normalizeTenantId(tenantId);
        if (normalizedTenantId == null) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }
        BffTenantSwitchDenialReason denialReason = tenantSwitchPolicy.denialReason(session);
        if (denialReason != null) {
            try {
                auditIngress.publishDenied(session, normalizedTenantId, denialReason);
            } catch (RuntimeException exception) {
                log.warn("BFF tenant switch denial security audit ingress failed | errorType={}",
                        exception.getClass().getSimpleName());
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .cacheControl(CacheControl.noStore()).build();
            }
            return ResponseEntity.status(HttpStatus.FORBIDDEN).cacheControl(CacheControl.noStore()).build();
        }
        try {
            auditIngress.publish(session, normalizedTenantId);
        } catch (RuntimeException exception) {
            log.warn("BFF tenant switch security audit ingress rejected the change | errorType={}",
                    exception.getClass().getSimpleName());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .cacheControl(CacheControl.noStore()).build();
        }
        if (!bffSessionStore.updateSessionIfSame(session, session.withSelectedTenantId(normalizedTenantId))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
        }
        // 敏感操作上下文作废（051 B7）：切租户后旧工作租户下的活跃挑战与未消费证据一律失效。
        invalidateSensitiveOperationContextQuietly(session.identity().principal().subject());
        log.info("BFF tenant context updated | subject={} tenantId={}",
                session.identity().principal().subject(), normalizedTenantId);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    private void invalidateSensitiveOperationContextQuietly(String subject) {
        if (sensitiveOperationInvalidationClient == null) {
            // 051 评审修复：装配缺失时显式留痕，B7 静默失效不再不可见。
            log.warn("BFF sensitive operation invalidation client is not assembled; "
                    + "context invalidation skipped (TTL backstop only)");
            return;
        }
        try {
            sensitiveOperationInvalidationClient.invalidateForSubject(subject);
        } catch (RuntimeException exception) {
            // 尽力而为：作废失败不阻断切换，挑战与证据由 TTL 兜底。
            log.warn("BFF sensitive operation context invalidation failed | errorType={}",
                    exception.getClass().getSimpleName());
        }
    }

    boolean canSwitchTenant(BffSession session) {
        return tenantSwitchPolicy.canSwitchTenant(session);
    }
}
