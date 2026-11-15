package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.context.TenantId;
import lombok.extern.slf4j.Slf4j;

/**
 * 敏感操作步进审计发布器（051 方案 §4.6）。
 *
 * <p>四类事件经宿主安全审计出箱落库：CHALLENGE_CREATED / VERIFIED / EXECUTED / REJECTED。
 * 属性映射（IamAuditAttribute 为框架 schema，宿主不扩字段）：
 * {@code POLICY_EVENT=场景名}、{@code TARGET_CLIENT_REFERENCE=操作引用}、
 * {@code POLICY_ID=策略版本}、REJECTED 另带 {@code REASON_CODE=拒绝原因枚举名}。</p>
 *
 * <p>由 {@code ApolloSensitiveOperationConfiguration} 装配：安全审计未启用时注入 NO_OP，
 * 不因缺依赖阻断特性装配。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Slf4j
public class SensitiveOperationAuditPublisher {

    /**
     * 挑战创建事件。
     */
    public static final IamAuditEventType CHALLENGE_CREATED =
            IamAuditEventType.of("SENSITIVE_OPERATION_CHALLENGE_CREATED");
    /**
     * 挑战验证通过事件。
     */
    public static final IamAuditEventType VERIFIED =
            IamAuditEventType.of("SENSITIVE_OPERATION_VERIFIED");
    /**
     * 证据消费并执行事件。
     */
    public static final IamAuditEventType EXECUTED =
            IamAuditEventType.of("SENSITIVE_OPERATION_EXECUTED");
    /**
     * 步进链路拒绝事件。
     */
    public static final IamAuditEventType REJECTED =
            IamAuditEventType.of("SENSITIVE_OPERATION_REJECTED");

    private final IamAuditEventPublisher auditEventPublisher;

    /**
     * 创建审计发布器。
     *
     * @param auditEventPublisher 安全审计事件发布器；未装配时按 NO_OP 处理
     */
    public SensitiveOperationAuditPublisher(IamAuditEventPublisher auditEventPublisher) {
        this.auditEventPublisher = auditEventPublisher == null
                ? IamAuditEventPublisher.NO_OP : auditEventPublisher;
    }

    /**
     * 发布挑战创建事件。
     *
     * @param tenantId           租户
     * @param subject            主体
     * @param clientId           客户端
     * @param operationType      场景名
     * @param operationReference 操作引用
     * @param policyVersion      策略版本
     */
    public void challengeCreated(String tenantId, String subject, String clientId,
                                 String operationType, String operationReference,
                                 String policyVersion) {
        publish(CHALLENGE_CREATED, IamAuditEventResult.SUCCESS, tenantId, subject, clientId,
                operationType, operationReference, policyVersion, null, null);
    }

    /**
     * 发布验证通过事件。
     *
     * @param tenantId           租户
     * @param subject            主体
     * @param clientId           客户端
     * @param operationType      场景名
     * @param operationReference 操作引用
     * @param policyVersion      策略版本
     * @param achievedAcr        达成 ACR
     */
    public void verified(String tenantId, String subject, String clientId, String operationType,
                         String operationReference, String policyVersion, String achievedAcr) {
        publish(VERIFIED, IamAuditEventResult.SUCCESS, tenantId, subject, clientId, operationType,
                operationReference, policyVersion, null, achievedAcr);
    }

    /**
     * 发布证据消费与执行事件。
     *
     * @param tenantId           租户
     * @param subject            主体
     * @param clientId           客户端
     * @param operationType      场景名
     * @param operationReference 操作引用
     * @param policyVersion      策略版本
     * @param succeeded          业务执行是否成功
     */
    public void executed(String tenantId, String subject, String clientId, String operationType,
                         String operationReference, String policyVersion, boolean succeeded) {
        executed(tenantId, subject, clientId, operationType, operationReference, policyVersion,
                succeeded, false);
    }

    /**
     * 发布证据消费与执行事件（总开关豁免执行带 bypass 标记，0013 D7）。
     *
     * @param bypass 豁免执行（spark-iam.sensitive-operation.enabled=false）：POLICY_DECISION
     *               记 EXECUTION_BYPASSED，事后审计可辨识「未经验证直接执行」
     */
    public void executed(String tenantId, String subject, String clientId, String operationType,
                         String operationReference, String policyVersion, boolean succeeded,
                         boolean bypass) {
        publish(EXECUTED, succeeded ? IamAuditEventResult.SUCCESS : IamAuditEventResult.FAILURE,
                tenantId, subject, clientId, operationType, operationReference, policyVersion,
                null, null, bypass);
    }

    /**
     * 发布拒绝事件。
     *
     * @param tenantId           租户
     * @param subject            主体（可缺失时传空串）
     * @param clientId           客户端
     * @param operationType      场景名
     * @param operationReference 操作引用（可空）
     * @param policyVersion      策略版本
     * @param reason             拒绝原因枚举名
     */
    public void rejected(String tenantId, String subject, String clientId, String operationType,
                         String operationReference, String policyVersion, String reason) {
        publish(REJECTED, IamAuditEventResult.DENIED, tenantId, subject, clientId, operationType,
                operationReference, policyVersion, reason, null, false);
    }

    private void publish(IamAuditEventType type, IamAuditEventResult result, String tenantId,
                         String subject, String clientId, String operationType,
                         String operationReference, String policyVersion, String reason,
                         String achievedAcr) {
        publish(type, result, tenantId, subject, clientId, operationType, operationReference,
                policyVersion, reason, achievedAcr, false);
    }

    private void publish(IamAuditEventType type, IamAuditEventResult result, String tenantId,
                         String subject, String clientId, String operationType,
                         String operationReference, String policyVersion, String reason,
                         String achievedAcr, boolean bypass) {
        try {
            IamAuditEvent.Builder builder = IamAuditEvent.builder(type, result)
                    .tenantId(TenantId.of(tenantId))
                    .clientId(clientId)
                    .actorRef(subject)
                    .attribute(IamAuditAttribute.POLICY_EVENT, operationType)
                    .attribute(IamAuditAttribute.POLICY_ID, policyVersion);
            if (operationReference != null && !operationReference.trim().isEmpty()) {
                builder.attribute(IamAuditAttribute.TARGET_CLIENT_REFERENCE, operationReference);
            }
            if (reason != null) {
                builder.attribute(IamAuditAttribute.REASON_CODE, reason);
            }
            if (achievedAcr != null) {
                builder.attribute(IamAuditAttribute.POLICY_DECISION, achievedAcr);
            }
            if (bypass) {
                builder.attribute(IamAuditAttribute.POLICY_DECISION, "EXECUTION_BYPASSED");
            }
            auditEventPublisher.publish(builder.build());
        } catch (RuntimeException exception) {
            // 审计为出箱式旁路：发布失败不阻断主流程，但必须留痕。
            log.error("Failed to publish sensitive operation audit event {}: {}", type,
                    exception.getMessage());
        }
    }
}
