package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 公共注册生命周期审计发布器
 * </p>
 * <p>
 * 将匿名注册与密码重置结果转换为脱敏安全审计事件，并优先通过可靠审计 Outbox 发布。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:18:00
 */
@Service
public class PublicRegistrationAuditPublisher {
    private final IamAuditEventPublisher publisher;
    private final SecurityAuditReferenceHasher referenceHasher;

    /**
     * 创建公共注册生命周期审计发布器
     *
     * @param publisherProvider       审计发布器提供者
     * @param referenceHasherProvider 引用脱敏器提供者
     */
    public PublicRegistrationAuditPublisher(ObjectProvider<IamAuditEventPublisher> publisherProvider,
                                            ObjectProvider<SecurityAuditReferenceHasher> referenceHasherProvider) {
        IamAuditEventPublisher candidatePublisher = publisherProvider.getIfAvailable();
        SecurityAuditReferenceHasher candidateHasher = referenceHasherProvider.getIfAvailable();
        this.publisher = candidatePublisher == null ? IamAuditEventPublisher.NO_OP : candidatePublisher;
        this.referenceHasher = candidateHasher == null ? SecurityAuditReferenceHasher.NO_OP : candidateHasher;
    }

    /**
     * 发布公共账号流程审计事件
     *
     * @param type       审计事件类型
     * @param tenantId   租户 ID
     * @param identifier 账号标识
     * @param success    处理是否成功
     * @param reason     失败原因码；成功时为 {@code null}
     */
    public void publish(String type, String tenantId, String identifier, boolean success, String reason) {
        IamAuditEvent.Builder event = IamAuditEvent.builder(IamAuditEventType.of(type),
                        success ? IamAuditEventResult.SUCCESS : IamAuditEventResult.DENIED)
                .actorRef(referenceHasher.reference(identifier))
                .attribute(IamAuditAttribute.TARGET_TENANT_REFERENCE, referenceHasher.reference(tenantId));
        if (reason != null) {
            event.attribute(IamAuditAttribute.REASON_CODE, reason);
        }
        publisher.publish(event.build());
    }
}
