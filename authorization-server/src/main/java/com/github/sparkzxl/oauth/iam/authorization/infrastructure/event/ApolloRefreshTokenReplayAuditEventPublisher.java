package com.github.sparkzxl.oauth.iam.authorization.infrastructure.event;

import com.github.sparkzxl.iam.core.audit.*;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEvent;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventPublisher;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventType;

/**
 * <p>
 * 将刷新令牌重放事件写入 Apollo 可靠安全审计 Outbox。
 * </p>
 *
 * <p>仅映射已由 SparkIAM 验证客户端的重放事件；原事件发布器始终保留，
 * 继续负责 Micrometer 和 best-effort 可观测性。此类不接收原始 Refresh Token、
 * 授权码或会话标识。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
public final class ApolloRefreshTokenReplayAuditEventPublisher implements AuthorizationServerEventPublisher {

    private final AuthorizationServerEventPublisher delegate;
    private final IamAuditEventPublisher auditEventPublisher;

    /**
     * 创建授权服务器事件装饰器。
     *
     * @param delegate            既有事件发布器
     * @param auditEventPublisher 可靠审计发布器
     */
    public ApolloRefreshTokenReplayAuditEventPublisher(AuthorizationServerEventPublisher delegate,
                                                       IamAuditEventPublisher auditEventPublisher) {
        this.delegate = delegate == null ? AuthorizationServerEventPublisher.NO_OP : delegate;
        this.auditEventPublisher = auditEventPublisher == null ? IamAuditEventPublisher.NO_OP : auditEventPublisher;
    }

    /**
     * 发布授权服务器事件，并仅将 Refresh Token 重放映射为可靠审计事件。
     *
     * @param event SparkIAM 已脱敏事件
     */
    @Override
    public void publish(AuthorizationServerEvent event) {
        if (event != null && AuthorizationServerEventType.REFRESH_TOKEN_REPLAY.equals(event.type())) {
            auditEventPublisher.publish(toAuditEvent(event));
        }
        delegate.publish(event);
    }

    private IamAuditEvent toAuditEvent(AuthorizationServerEvent event) {
        IamAuditEvent.Builder builder = IamAuditEvent.builder(IamAuditEventType.REFRESH_TOKEN_REPLAY_DETECTED,
                        IamAuditEventResult.DENIED)
                .occurredAt(event.timestamp())
                .clientId(event.clientId())
                .correlationId(event.correlationId())
                .causationId(event.causationId())
                .attribute(IamAuditAttribute.GRANT_TYPE, event.grantType());
        if (event.errorCode() != null) {
            builder.attribute(IamAuditAttribute.REASON_CODE, event.errorCode());
        }
        return builder.build();
    }
}
