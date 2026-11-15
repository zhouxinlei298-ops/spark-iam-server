package com.github.sparkzxl.oauth.iam.telemetry.application.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import java.time.Instant;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.SecurityAuditOutboxRepository;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.SecurityAuditOutbox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 安全审计发件箱Publisher测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class SecurityAuditOutboxPublisherTest {

    @Mock
    private SecurityAuditOutboxRepository outboxRepository;

    @Test
    void persistsSanitizedEventInCurrentTransactionOutbox() {
        when(outboxRepository.count(any(Wrapper.class))).thenReturn(0L);
        when(outboxRepository.save(any(SecurityAuditOutbox.class))).thenReturn(true);

        publisher().publish(event());

        ArgumentCaptor<SecurityAuditOutbox> captor = ArgumentCaptor.forClass(SecurityAuditOutbox.class);
        verify(outboxRepository).save(captor.capture());
        SecurityAuditOutbox outbox = captor.getValue();
        assertEquals("event-1", outbox.getEventId());
        assertEquals("1", outbox.getSchemaVersion());
        assertEquals("POLICY_DENIED", outbox.getEventType());
        assertEquals("DENIED", outbox.getResult());
        assertEquals("PENDING", outbox.getStatus());
        assertEquals(0, outbox.getRetryCount().intValue());
        assertTrue(outbox.getPayloadJson().contains("public-client-pkce"));
        assertTrue(outbox.getPayloadJson().contains("[REDACTED]"));
        assertEquals("portal-client", (String) JsonUtils.getJson().toMap(outbox.getPayloadJson()).get("clientId"));
    }

    @Test
    void reusesEventIdInsteadOfWritingDuplicateOutboxRecord() {
        when(outboxRepository.count(any(Wrapper.class))).thenReturn(1L);

        publisher().publish(event());

        verify(outboxRepository, never()).save(any(SecurityAuditOutbox.class));
    }

    @Test
    void propagatesInsertFailureForFailClosedCaller() {
        when(outboxRepository.count(any(Wrapper.class))).thenReturn(0L);
        when(outboxRepository.save(any(SecurityAuditOutbox.class))).thenReturn(false);

        assertThrows(IllegalStateException.class, () -> publisher().publish(event()));
    }

    @Test
    void concurrentDuplicateEventIdIsTreatedAsAlreadyPersisted() {
        when(outboxRepository.count(any(Wrapper.class))).thenReturn(0L, 1L);
        when(outboxRepository.save(any(SecurityAuditOutbox.class)))
                .thenThrow(new DuplicateKeyException("uk_iam_audit_outbox_event"));

        assertDoesNotThrow(() -> publisher().publish(event()));

        verify(outboxRepository, times(2)).count(any(Wrapper.class));
    }

    @Test
    void duplicateKeyWithoutPersistedEventRemainsFailClosed() {
        when(outboxRepository.count(any(Wrapper.class))).thenReturn(0L, 0L);
        when(outboxRepository.save(any(SecurityAuditOutbox.class)))
                .thenThrow(new DuplicateKeyException("uk_iam_audit_outbox_event"));

        assertThrows(DuplicateKeyException.class, () -> publisher().publish(event()));
    }

    private SecurityAuditOutboxPublisher publisher() {
        return new SecurityAuditOutboxPublisher(outboxRepository);
    }

    private IamAuditEvent event() {
        return IamAuditEvent.builderWithEventId("event-1", IamAuditEventType.POLICY_DENIED,
                        IamAuditEventResult.DENIED)
                .occurredAt(Instant.parse("2026-08-15T00:00:00Z"))
                .clientId("portal-client")
                .actorRef("access_token=secret-value")
                .attribute(IamAuditAttribute.POLICY_ID, "public-client-pkce")
                .build();
    }
}
