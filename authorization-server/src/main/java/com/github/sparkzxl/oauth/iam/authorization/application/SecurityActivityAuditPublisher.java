package com.github.sparkzxl.oauth.iam.authorization.application;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 用户安全活动统一审计发布器。
 * </p>
 *
 * <p>该发布器只输出版本化、字段受控的安全活动事件；主体和租户先转换为不可逆
 * opaque 引用，明文用户名、手机号、验证码、恢复码和凭据材料一律不入事件。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23
 */
@Service
public class SecurityActivityAuditPublisher {

    /**
     * TOTP 附加验证绑定成功。
     */
    public static final IamAuditEventType TOTP_ENROLLMENT_CONFIRMED =
            IamAuditEventType.of("SECURITY_ACTIVITY_TOTP_ENROLLMENT_CONFIRMED");

    /**
     * 短信附加验证绑定成功。
     */
    public static final IamAuditEventType SMS_ENROLLMENT_CONFIRMED =
            IamAuditEventType.of("SECURITY_ACTIVITY_SMS_ENROLLMENT_CONFIRMED");

    /**
     * 附加验证凭据被停用。
     */
    public static final IamAuditEventType VERIFICATION_CREDENTIAL_DISABLED =
            IamAuditEventType.of("SECURITY_ACTIVITY_VERIFICATION_CREDENTIAL_DISABLED");

    /**
     * 恢复码批次重新生成。
     */
    public static final IamAuditEventType RECOVERY_CODES_GENERATED =
            IamAuditEventType.of("SECURITY_ACTIVITY_RECOVERY_CODES_GENERATED");

    /**
     * 恢复码批次全部撤销。
     */
    public static final IamAuditEventType RECOVERY_CODES_REVOKED =
            IamAuditEventType.of("SECURITY_ACTIVITY_RECOVERY_CODES_REVOKED");

    private final IamAuditEventPublisher publisher;
    private final SecurityAuditReferenceHasher referenceHasher;

    /**
     * 创建安全活动审计发布器。
     *
     * @param publisherProvider       可靠审计发布器提供者
     * @param referenceHasherProvider 审计引用脱敏器提供者
     */
    public SecurityActivityAuditPublisher(ObjectProvider<IamAuditEventPublisher> publisherProvider,
                                          ObjectProvider<SecurityAuditReferenceHasher> referenceHasherProvider) {
        IamAuditEventPublisher candidatePublisher = publisherProvider.getIfAvailable();
        SecurityAuditReferenceHasher candidateHasher = referenceHasherProvider.getIfAvailable();
        this.publisher = candidatePublisher == null ? IamAuditEventPublisher.NO_OP : candidatePublisher;
        this.referenceHasher = candidateHasher == null ? SecurityAuditReferenceHasher.NO_OP : candidateHasher;
    }

    /**
     * 在当前业务事务中发布安全活动成功事件。
     *
     * @param type    稳定安全活动事件类型
     * @param subject 已认证操作主体
     */
    public void publishSuccess(IamAuditEventType type, AuthenticatedSubject subject) {
        if (type == null || subject == null) {
            throw new IllegalArgumentException("security activity type and subject are required");
        }
        publisher.publish(IamAuditEvent.builder(type, IamAuditEventResult.SUCCESS)
                .clientId(subject.clientId())
                .actorRef(referenceHasher.reference(String.valueOf(subject.userId())))
                .attribute(IamAuditAttribute.TARGET_TENANT_REFERENCE,
                        referenceHasher.reference(subject.tenantId()))
                .build());
    }
}
