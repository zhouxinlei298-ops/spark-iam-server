package org.apollo.oauth.iam.telemetry.application.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.apollo.oauth.iam.telemetry.application.model.SecurityAuditOutboxMetricsVO;
import org.apollo.oauth.iam.telemetry.application.model.SecurityAuditOutboxStatus;
import org.apollo.oauth.iam.telemetry.domain.repository.SecurityAuditOutboxRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 安全审计 Outbox 状态快照服务。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam.security-audit", name = "enabled", havingValue = "true")
public class SecurityAuditOutboxMetricsService {

    private static final DateTimeFormatter GENERATED_AT_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final SecurityAuditOutboxRepository outboxRepository;

    /**
     * SecurityAuditOutboxMetricsService构造器。
     *
     * @param outboxRepository 发件箱Repository参数
     */
    public SecurityAuditOutboxMetricsService(SecurityAuditOutboxRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    /**
     * 查询安全审计 Outbox 的当前状态计数快照。
     *
     * <p>结果只包含状态聚合数和生成时间，不返回事件 ID、载荷或任何敏感字段。</p>
     *
     * @return 安全审计 Outbox 只读状态快照
     */
    public SecurityAuditOutboxMetricsVO snapshot() {
        SecurityAuditOutboxMetricsVO snapshot = new SecurityAuditOutboxMetricsVO();
        snapshot.setPendingCount(outboxRepository.countByStatus(SecurityAuditOutboxStatus.PENDING.name()));
        snapshot.setProcessingCount(outboxRepository.countByStatus(SecurityAuditOutboxStatus.PROCESSING.name()));
        snapshot.setRetryCount(outboxRepository.countByStatus(SecurityAuditOutboxStatus.RETRY.name()));
        snapshot.setSentCount(outboxRepository.countByStatus(SecurityAuditOutboxStatus.SENT.name()));
        snapshot.setDeadLetterCount(outboxRepository.countByStatus(SecurityAuditOutboxStatus.DEAD_LETTER.name()));
        snapshot.setGeneratedAt(GENERATED_AT_FORMATTER.format(LocalDateTime.now()));
        return snapshot;
    }
}
