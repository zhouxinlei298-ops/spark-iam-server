package com.github.sparkzxl.oauth.iam.telemetry.application.service;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.FlowSecurityAuditContext;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 发布 Flow 版本的可靠安全审计适配器。
 * </p>
 *
 * <p>未启用安全审计时显式使用 NO_OP，保持既有发布行为。启用后由 Outbox
 * 发布器在当前 Flow 发布事务内写入事件；写入失败会回滚发布，不能复用
 * after-commit 的 Flow 缓存失效 Outbox。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Service
public class FlowPublicationSecurityAuditPublisher {

    private final IamAuditEventPublisher auditEventPublisher;
    private final SecurityAuditReferenceHasher referenceHasher;

    /**
     * 创建 Spring 管理的 Flow 安全审计适配器。
     *
     * @param auditEventPublisherProvider 可选可靠审计发布器
     * @param referenceHasherProvider     可选不可逆引用器
     */
    @Autowired
    public FlowPublicationSecurityAuditPublisher(ObjectProvider<IamAuditEventPublisher> auditEventPublisherProvider,
                                                 ObjectProvider<SecurityAuditReferenceHasher> referenceHasherProvider) {
        this(auditEventPublisherProvider == null ? null : auditEventPublisherProvider.getIfAvailable(),
                referenceHasherProvider == null ? null : referenceHasherProvider.getIfAvailable());
    }

    /**
     * 创建未启用安全审计时使用的空适配器。
     */
    public FlowPublicationSecurityAuditPublisher() {
        this(null, (SecurityAuditReferenceHasher) null);
    }

    /**
     * 创建发布审计适配器。
     *
     * @param auditEventPublisher 可选可靠审计发布器
     */
    public FlowPublicationSecurityAuditPublisher(IamAuditEventPublisher auditEventPublisher) {
        this(auditEventPublisher, null);
    }

    /**
     * 创建带不可逆引用器的 Flow 安全审计适配器。
     *
     * @param auditEventPublisher 可靠审计发布器
     * @param referenceHasher     部署私有引用器
     */
    public FlowPublicationSecurityAuditPublisher(IamAuditEventPublisher auditEventPublisher,
                                                 SecurityAuditReferenceHasher referenceHasher) {
        this.auditEventPublisher = auditEventPublisher == null
                ? IamAuditEventPublisher.NO_OP : auditEventPublisher;
        this.referenceHasher = referenceHasher == null ? SecurityAuditReferenceHasher.NO_OP : referenceHasher;
    }

    /**
     * 在当前业务事务内记录已发布的不可变 Flow 版本。
     *
     * @param context 仅由已加载草稿和已发布版本构造的上下文
     */
    public void publish(FlowSecurityAuditContext context) {
        publish(IamAuditEventType.FLOW_PUBLISHED, context);
    }

    /**
     * 在当前业务事务内记录租户 Flow 实际恢复为平台默认状态。
     *
     * @param context 仅由已加载选择记录和已发布版本构造的上下文
     */
    public void restoreDefault(FlowSecurityAuditContext context) {
        publish(IamAuditEventType.FLOW_DEFAULT_RESTORED, context);
    }

    private void publish(IamAuditEventType type, FlowSecurityAuditContext context) {
        if (context == null) {
            throw new IllegalArgumentException("flow security audit context must not be null");
        }
        auditEventPublisher.publish(IamAuditEvent.builder(type,
                        IamAuditEventResult.SUCCESS)
                .actorRef(referenceHasher.reference(context.actorId()))
                .correlationId(context.correlationId())
                .attribute(IamAuditAttribute.FLOW_KEY, context.flowKey())
                .attribute(IamAuditAttribute.FLOW_TYPE, context.flowType())
                .attribute(IamAuditAttribute.FLOW_VERSION, asString(context.version()))
                .attribute(IamAuditAttribute.FLOW_CONTENT_HASH, context.contentHash())
                .attribute(IamAuditAttribute.FLOW_PREVIOUS_VERSION, asString(context.previousVersion()))
                .attribute(IamAuditAttribute.FLOW_TENANT_REFERENCE,
                        referenceHasher.reference(context.tenantId()))
                .build());
    }

    private static String asString(Integer value) {
        return value == null ? null : String.valueOf(value);
    }
}
