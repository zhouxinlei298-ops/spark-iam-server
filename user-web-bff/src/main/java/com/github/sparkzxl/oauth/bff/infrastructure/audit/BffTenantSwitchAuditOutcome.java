package com.github.sparkzxl.oauth.bff.infrastructure.audit;

/**
 * BFF租户切换审计结果。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
enum BffTenantSwitchAuditOutcome {

    ACCEPTED("BFF_TENANT_SWITCH_ACCEPTED", "SUCCESS", false),
    DENIED("BFF_TENANT_SWITCH_DENIED", "DENIED", true);

    private final String eventType;
    private final String result;
    private final boolean requiresReason;

    BffTenantSwitchAuditOutcome(String eventType, String result, boolean requiresReason) {
        this.eventType = eventType;
        this.result = result;
        this.requiresReason = requiresReason;
    }

    String eventType() {
        return eventType;
    }

    String result() {
        return result;
    }

    boolean requiresReason() {
        return requiresReason;
    }
}
