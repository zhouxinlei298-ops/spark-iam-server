package com.github.sparkzxl.oauth.iam.telemetry.application.model;

import lombok.Data;


/**
 * <p>
 * 安全审计 Outbox 只读状态快照，仅包含低基数计数。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Data
public class SecurityAuditOutboxMetricsVO {

    private long pendingCount;

    private long processingCount;

    private long retryCount;

    private long sentCount;

    private long deadLetterCount;

    private String generatedAt;
}
