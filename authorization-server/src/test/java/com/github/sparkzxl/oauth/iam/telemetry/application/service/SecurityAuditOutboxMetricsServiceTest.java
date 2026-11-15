package com.github.sparkzxl.oauth.iam.telemetry.application.service;

import com.github.sparkzxl.oauth.iam.telemetry.application.model.SecurityAuditOutboxMetricsVO;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.SecurityAuditOutboxStatus;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.SecurityAuditOutboxRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 安全审计发件箱Metrics服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-15
 */
@ExtendWith(MockitoExtension.class)
class SecurityAuditOutboxMetricsServiceTest {

    @Mock
    private SecurityAuditOutboxRepository outboxRepository;

    @Test
    void snapshotOnlyAggregatesKnownOutboxStatuses() {
        when(outboxRepository.countByStatus(SecurityAuditOutboxStatus.PENDING.name())).thenReturn(3L);
        when(outboxRepository.countByStatus(SecurityAuditOutboxStatus.PROCESSING.name())).thenReturn(1L);
        when(outboxRepository.countByStatus(SecurityAuditOutboxStatus.RETRY.name())).thenReturn(2L);
        when(outboxRepository.countByStatus(SecurityAuditOutboxStatus.SENT.name())).thenReturn(18L);
        when(outboxRepository.countByStatus(SecurityAuditOutboxStatus.DEAD_LETTER.name())).thenReturn(1L);

        SecurityAuditOutboxMetricsVO snapshot = new SecurityAuditOutboxMetricsService(outboxRepository).snapshot();

        assertEquals(3L, snapshot.getPendingCount());
        assertEquals(1L, snapshot.getProcessingCount());
        assertEquals(2L, snapshot.getRetryCount());
        assertEquals(18L, snapshot.getSentCount());
        assertEquals(1L, snapshot.getDeadLetterCount());
        assertNotNull(snapshot.getGeneratedAt());
        verifyNoMoreInteractions(outboxRepository);
    }
}
