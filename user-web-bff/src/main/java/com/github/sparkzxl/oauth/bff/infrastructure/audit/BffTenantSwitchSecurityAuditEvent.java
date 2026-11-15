package com.github.sparkzxl.oauth.bff.infrastructure.audit;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * <p>
 * BFF 租户切换安全审计 HTTP 信封。
 * </p>
 *
 * <p>该信封有意不包含 BFF Cookie、会话标识、CSRF、Access Token、Refresh Token
 * 或服务凭据。幂等键仅通过 HTTP Header 传递。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-16
 */
public final class BffTenantSwitchSecurityAuditEvent {

    /**
     * 租户切换事件的稳定类型。
     */
    public static final String EVENT_TYPE = BffTenantSwitchAuditOutcome.ACCEPTED.eventType();

    /**
     * 审计事件成功结果。
     */
    public static final String RESULT = BffTenantSwitchAuditOutcome.ACCEPTED.result();

    /**
     * 租户切换拒绝事件的稳定类型。
     */
    public static final String DENIED_EVENT_TYPE = BffTenantSwitchAuditOutcome.DENIED.eventType();

    /**
     * 审计事件拒绝结果。
     */
    public static final String DENIED_RESULT = BffTenantSwitchAuditOutcome.DENIED.result();

    private final BffTenantSwitchAuditOutcome outcome;
    private final String clientId;
    private final String actorRef;
    private final String sourceTenantRef;
    private final String targetTenantRef;
    private final String reasonCode;
    private final String correlationId;
    private final String idempotencyKey;

    BffTenantSwitchSecurityAuditEvent(BffTenantSwitchAuditOutcome outcome, String clientId, String actorRef,
                                      String sourceTenantRef, String targetTenantRef, String reasonCode,
                                      String correlationId, String idempotencyKey) {
        if (outcome == null) {
            throw new IllegalArgumentException("tenant switch audit outcome is required");
        }
        this.outcome = outcome;
        this.clientId = requireText(clientId, "clientId");
        this.actorRef = requireText(actorRef, "actorRef");
        this.sourceTenantRef = requireText(sourceTenantRef, "sourceTenantRef");
        this.targetTenantRef = requireText(targetTenantRef, "targetTenantRef");
        this.reasonCode = trimToNull(reasonCode);
        if (outcome.requiresReason() && this.reasonCode == null) {
            throw new IllegalArgumentException("denied tenant switch reasonCode must not be blank");
        }
        if (!outcome.requiresReason() && this.reasonCode != null) {
            throw new IllegalArgumentException("accepted tenant switch must not carry reasonCode");
        }
        this.correlationId = trimToNull(correlationId);
        this.idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
    }

    /**
     * 获取 HTTP 幂等键。
     *
     * @return 不可逆派生的幂等键
     */
    public String idempotencyKey() {
        return idempotencyKey;
    }

    /**
     * 构造可发送的最小审计正文。
     *
     * @return 不含任何会话、令牌、Cookie 或服务凭据的请求正文
     */
    public Map<String, String> requestBody() {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("event_type", outcome.eventType());
        body.put("result", outcome.result());
        body.put("client_id", clientId);
        body.put("actor_ref", actorRef);
        body.put("source_tenant_ref", sourceTenantRef);
        body.put("target_tenant_ref", targetTenantRef);
        if (reasonCode != null) {
            body.put("reason_code", reasonCode);
        }
        if (correlationId != null) {
            body.put("correlation_id", correlationId);
        }
        return body;
    }

    private static String requireText(String value, String name) {
        String normalized = trimToNull(value);
        if (normalized == null) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return normalized;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
