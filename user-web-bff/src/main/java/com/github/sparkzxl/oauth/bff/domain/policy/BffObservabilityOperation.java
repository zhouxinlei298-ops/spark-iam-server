package com.github.sparkzxl.oauth.bff.domain.policy;

/**
 * BFF可观测Operation。
 *
 * @author zhouxinlei
 * @since 2026-09-17
 */
public enum BffObservabilityOperation {

    BFF_SESSION_CREATED("bff-session-created"),
    BFF_SESSION_INVALID("bff-session-invalid"),
    BFF_SESSION_ASSEMBLY_FAILED("bff-session-assembly-failed"),
    BFF_SESSION_LOGGED_OUT("bff-session-logged-out"),
    BFF_SESSION_MISS("bff-session-miss"),
    BFF_SESSION_UNAUTHORIZED("bff-session-unauthorized"),
    BFF_CSRF_FORBIDDEN("bff-csrf-forbidden"),
    BFF_CALLBACK_ERROR("bff-callback-error"),
    BFF_TOKEN_REFRESHED("bff-token-refreshed"),
    BFF_TOKEN_REFRESH_FAILED("bff-token-refresh-failed"),
    BFF_SESSION_STORE_WRITE_ERROR("bff-session-store-write-error"),
    BFF_SESSION_SECURITY_LISTED("bff-session-security-listed"),
    BFF_SESSION_REVOKED("bff-session-revoked"),
    BFF_SESSION_OTHERS_REVOKED("bff-session-others-revoked"),
    /**
     * 交互超时后可恢复：重建授权事务并携带一次性 recovery_token 重启（最多一次）。
     */
    BFF_INTERACTION_RECOVERY_ATTEMPT("bff-interaction-recovery-attempt");

    private final String value;

    BffObservabilityOperation(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
