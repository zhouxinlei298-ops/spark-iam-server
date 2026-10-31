package org.apollo.oauth.iam.authorization.application.sensitive;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidence;
import java.util.Map;
import java.util.Optional;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import org.apollo.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import org.apollo.oauth.iam.authorization.application.exception.SensitiveOperationException;
import org.apollo.oauth.iam.authorization.application.port.AdminAuthenticatedIdentityProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 敏感操作执行守卫门面（051 方案 §4.3 / T3），实现管理面守卫端口。
 *
 * <p>Controller 内固定顺序 = 廉价校验（参数/存在性/状态/权限）→
 * {@link #requireExecutionPermission}（原子消费一次性证据）→ 纯副作用。证据按
 * (主体归属租户, 主体, 场景, 引用, 参数哈希) 绑定；缺失 / 已消费 / 参数被改一律拒绝。
 * 禁止反向顺序：先执行后消费 = 执行成功而消费失败即绕过验证（fail-closed 红线）。</p>
 *
 * <p>灰度（§8）：enforce=false 时缺证据只记 AUDIT_ONLY 告警审计并放行；enforce=true
 * 缺证据抛 403。消费成功后由调用方在业务结果上回调 {@link #reportExecution}
 * 补 EXECUTED 审计（含失败）。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class SensitiveOperationGuard implements SensitiveOperationGuardPort {

    private final ApolloSensitiveOperationConfirmationAdapter confirmationAdapter;
    private final SensitiveOperationEvidenceTracker evidenceTracker;
    private final SensitiveOperationAuditPublisher auditPublisher;
    private final AdminAuthenticatedIdentityProvider identityProvider;
    private final CurrentTenantProvider currentTenantProvider;
    private final SensitiveOperationEnforcePolicy enforcePolicy;

    /**
     * 创建执行守卫。
     *
     * @param confirmationAdapter   确认适配器
     * @param evidenceTracker       证据追踪
     * @param auditPublisher        审计发布器
     * @param identityProvider      管理面身份端口
     * @param currentTenantProvider 工作租户端口
     * @param enforcePolicy         灰度开关端口
     */
    public SensitiveOperationGuard(ApolloSensitiveOperationConfirmationAdapter confirmationAdapter,
                                   SensitiveOperationEvidenceTracker evidenceTracker,
                                   SensitiveOperationAuditPublisher auditPublisher,
                                   AdminAuthenticatedIdentityProvider identityProvider,
                                   CurrentTenantProvider currentTenantProvider,
                                   SensitiveOperationEnforcePolicy enforcePolicy) {
        this.confirmationAdapter = confirmationAdapter;
        this.evidenceTracker = evidenceTracker;
        this.auditPublisher = auditPublisher;
        this.identityProvider = identityProvider;
        this.currentTenantProvider = currentTenantProvider;
        this.enforcePolicy = enforcePolicy;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SensitiveOperationExecutionTicket requireExecutionPermission(String operationType,
                                                                        String operationReference,
                                                                        Map<String, String> params) {
        SensitiveOperationType type = SensitiveOperationType.parse(operationType);
        if (type == null || operationReference == null || operationReference.trim().isEmpty()) {
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                    "sensitive operation type or reference is invalid");
        }
        String reference = operationReference.trim();
        String hash;
        try {
            hash = SensitiveOperationHashCalculator.compute(type.name(), reference,
                    type.hashParams(), params);
        } catch (IllegalArgumentException exception) {
            throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_INVALID_REQUEST,
                    "sensitive operation parameters are invalid", exception, null);
        }
        AuthenticatedIdentity identity = identityProvider.requiredIdentity();
        String homeTenant = identity.principal().tenantId();
        String subject = identity.principal().subject();
        String clientId = identityProvider.requiredClientId();
        String workTenant = currentTenantProvider.currentTenantId();

        Optional<OperationConfirmationEvidence> consumed = confirmationAdapter.consumeForExecution(
                TenantId.of(homeTenant), subject, type.name(), reference, hash);
        if (consumed.isPresent()) {
            evidenceTracker.markConsumed(homeTenant, subject, type.name(), reference, hash);
            return ticket(type, reference, workTenant, subject, clientId, false);
        }
        String reason = rejectionReason(homeTenant, subject, type.name(), reference, hash);
        if (!enforcePolicy.enforce()) {
            auditPublisher.rejected(workTenant, subject, clientId, type.name(), reference,
                    ApolloSensitiveOperationPolicy.POLICY_VERSION, reason, true);
            return ticket(type, reference, workTenant, subject, clientId, true);
        }
        auditPublisher.rejected(workTenant, subject, clientId, type.name(), reference,
                ApolloSensitiveOperationPolicy.POLICY_VERSION, reason, false);
        throw new SensitiveOperationException(SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED,
                "verified evidence is required to execute this operation");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void reportExecution(SensitiveOperationExecutionTicket ticket, boolean succeeded) {
        if (ticket == null) {
            return;
        }
        auditPublisher.executed(ticket.getWorkTenant(), ticket.getSubject(), ticket.getClientId(),
                ticket.getOperationType(), ticket.getOperationReference(),
                ticket.getPolicyVersion(), succeeded, ticket.isAuditOnlyMissingEvidence());
    }

    private String rejectionReason(String homeTenant, String subject, String operationType,
                                   String reference, String hash) {
        String marker = evidenceTracker.marker(homeTenant, subject, operationType, reference);
        if (marker == null) {
            return "EVIDENCE_MISSING";
        }
        if (hash.equals(markerHash(marker))) {
            // 引用维度有标记且哈希一致：证据已被消费或并发双开竞态（§7 EVIDENCE_CONSUMED）。
            return "EVIDENCE_CONSUMED";
        }
        // 标记携带的哈希与本次参数不一致：参数被改后框架 GET+DEL 销毁了证据（§7 HASH_MISMATCH）。
        return "HASH_MISMATCH";
    }

    private static String markerHash(String marker) {
        int separator = marker.indexOf(':');
        return separator < 0 ? "" : marker.substring(separator + 1);
    }

    private static SensitiveOperationExecutionTicket ticket(SensitiveOperationType type,
                                                            String reference, String workTenant,
                                                            String subject, String clientId,
                                                            boolean auditOnly) {
        return new SensitiveOperationExecutionTicket(type.name(), reference, workTenant, subject,
                clientId, ApolloSensitiveOperationPolicy.POLICY_VERSION, auditOnly);
    }
}
