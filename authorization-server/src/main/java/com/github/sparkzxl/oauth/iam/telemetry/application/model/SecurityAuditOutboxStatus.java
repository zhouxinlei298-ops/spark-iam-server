package com.github.sparkzxl.oauth.iam.telemetry.application.model;

/**
 * <p>
 * 安全审计 Outbox 投递状态。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
public enum SecurityAuditOutboxStatus {

    PENDING,
    PROCESSING,
    RETRY,
    SENT,
    DEAD_LETTER
}
