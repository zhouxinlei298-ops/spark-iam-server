package com.github.sparkzxl.oauth.administration.platform.application.model;

/**
 * 稳定的单项结果码，枚举值不得携带敏感详情。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public enum ProtectedFieldRevealErrorCode {
    OK,
    INVALID_REQUEST,
    CALLER_NOT_ALLOWED,
    TENANT_MISMATCH,
    OWNER_NOT_FOUND,
    FIELD_NOT_ALLOWED,
    PROJECTION_MISSING,
    BATCH_LIMIT_EXCEEDED,
    DATA_PROTECTION_UNAVAILABLE,
    AUDIT_UNAVAILABLE
}
