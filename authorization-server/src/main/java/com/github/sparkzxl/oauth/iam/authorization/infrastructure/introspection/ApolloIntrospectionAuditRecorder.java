package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.server.event.AuthorizationServerCorrelation;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * <p>
 * 跨客户端内省范围判定的审计记录器。
 * </p>
 *
 * <p>只记录调用方 client、目标 client、目标租户引用、判定结果与关联 ID；<b>不接收也不记录
 * 令牌原文</b>，因为策略端口本身只拿到两个 client id。审计属于辅助能力，按 best-effort 处理：
 * 写入失败只记日志，不改写已经做出的安全判定（判定本身由策略 fail-closed 保证）。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
public class ApolloIntrospectionAuditRecorder {

    private static final Logger log = LoggerFactory.getLogger(ApolloIntrospectionAuditRecorder.class);

    /**
     * 宿主定义的稳定审计事件类型；跨客户端内省属宿主登记的范围决策，不进框架常量表。
     */
    private static final IamAuditEventType EVENT_TYPE =
            IamAuditEventType.of("INTROSPECTION_CROSS_CLIENT");

    private static final String POLICY_ID = "introspection.cross-client";

    private final IamAuditEventPublisher auditEventPublisher;

    /**
     * 创建内省范围审计记录器
     *
     * @param auditEventPublisher 可靠安全审计发布器；为空时降级 NO_OP
     */
    public ApolloIntrospectionAuditRecorder(IamAuditEventPublisher auditEventPublisher) {
        this.auditEventPublisher = auditEventPublisher == null
                ? IamAuditEventPublisher.NO_OP : auditEventPublisher;
    }

    /**
     * 记录一次跨客户端内省判定
     *
     * @param callerClientId 已验证的调用方客户端 ID
     * @param callerTenantId 调用方所属租户；未知时为空
     * @param tokenClientId  令牌所属客户端 ID
     * @param tokenTenantId  令牌所属客户端租户；未知时为空
     * @param outcome        范围判定结果分类
     */
    public void record(String callerClientId, String callerTenantId, String tokenClientId,
                       String tokenTenantId, ApolloIntrospectionScopeOutcome outcome) {
        try {
            IamAuditEvent.Builder builder = IamAuditEvent.builder(EVENT_TYPE,
                            outcome.allowed() ? IamAuditEventResult.SUCCESS : IamAuditEventResult.DENIED)
                    .clientId(callerClientId)
                    .correlationId(AuthorizationServerCorrelation.current())
                    .attribute(IamAuditAttribute.POLICY_ID, POLICY_ID)
                    .attribute(IamAuditAttribute.POLICY_DECISION, outcome.allowed() ? "ALLOW" : "DENY")
                    .attribute(IamAuditAttribute.REASON_CODE, outcome.name())
                    .attribute(IamAuditAttribute.TARGET_CLIENT_REFERENCE, tokenClientId);
            if (StringUtils.isNotBlank(callerTenantId)) {
                // 审计记录归属调用方租户，便于按租户检索「谁在自省谁」
                builder.tenantId(TenantId.of(callerTenantId));
            }
            if (StringUtils.isNotBlank(tokenTenantId)) {
                builder.attribute(IamAuditAttribute.TARGET_TENANT_REFERENCE, tokenTenantId);
            }
            auditEventPublisher.publish(builder.build());
        } catch (RuntimeException exception) {
            log.warn("Cross-client introspection audit record failed (best-effort): caller={}, target={}, outcome={}",
                    callerClientId, tokenClientId, outcome, exception);
        }
    }
}
