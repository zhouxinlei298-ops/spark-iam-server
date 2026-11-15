package com.github.sparkzxl.oauth.iam.telemetry.application.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.github.sparkzxl.core.json.JsonUtils;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.SecurityAuditOutboxRepository;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.SecurityAuditRecordRepository;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.SecurityAuditOutbox;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.SecurityAuditRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 安全审计发件箱Delivery服务测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class SecurityAuditOutboxDeliveryServiceTest {

    @Mock
    private SecurityAuditOutboxRepository outboxRepository;
    @Mock
    private SecurityAuditRecordRepository recordRepository;

    @Test
    void storesRecordAndMarksClaimedOutboxAsSent() {
        when(recordRepository.count(any(Wrapper.class))).thenReturn(0L);
        when(recordRepository.save(any(SecurityAuditRecord.class))).thenReturn(true);
        when(outboxRepository.update(any(UpdateWrapper.class))).thenReturn(true);

        deliveryService().deliver(outbox());

        ArgumentCaptor<SecurityAuditRecord> captor = ArgumentCaptor.forClass(SecurityAuditRecord.class);
        verify(recordRepository).save(captor.capture());
        SecurityAuditRecord record = captor.getValue();
        assertEquals("event-1", record.getEventId());
        assertEquals("tenant-a", record.getTenantId());
        assertEquals("portal-client", record.getClientId());
        Map<String, Object> attributes = JsonUtils.getJson().toMap(record.getAttributesJson());
        assertEquals("public-client-pkce", attributes == null ? null : attributes.get("policy_id"));
        verify(outboxRepository).update(any(UpdateWrapper.class));
    }

    @Test
    void duplicateConsumerDeliveryDoesNotCreateSecondAuditRecord() {
        when(recordRepository.count(any(Wrapper.class))).thenReturn(1L);
        when(outboxRepository.update(any(UpdateWrapper.class))).thenReturn(true);

        deliveryService().deliver(outbox());

        verify(recordRepository, never()).save(any(SecurityAuditRecord.class));
        verify(outboxRepository).update(any(UpdateWrapper.class));
    }

    @Test
    void invalidPayloadFailsTheDeliveryTransaction() {
        SecurityAuditOutbox invalid = outbox().setPayloadJson("{}");

        assertThrows(IllegalArgumentException.class, () -> deliveryService().deliver(invalid));
    }

    @Test
    void concurrentRecordInsertIsTreatedAsAlreadyDelivered() {
        when(recordRepository.count(any(Wrapper.class))).thenReturn(0L, 1L);
        when(recordRepository.save(any(SecurityAuditRecord.class)))
                .thenThrow(new DuplicateKeyException("uk_iam_audit_record_event"));
        when(outboxRepository.update(any(UpdateWrapper.class))).thenReturn(true);

        deliveryService().deliver(outbox());

        verify(outboxRepository).update(any(UpdateWrapper.class));
    }

    @Test
    void duplicateRecordKeyWithoutPersistedRecordFailsTheTransaction() {
        when(recordRepository.count(any(Wrapper.class))).thenReturn(0L, 0L);
        when(recordRepository.save(any(SecurityAuditRecord.class)))
                .thenThrow(new DuplicateKeyException("uk_iam_audit_record_event"));

        assertThrows(DuplicateKeyException.class, () -> deliveryService().deliver(outbox()));
        verify(outboxRepository, never()).update(any(UpdateWrapper.class));
    }

    private SecurityAuditOutboxDeliveryService deliveryService() {
        return new SecurityAuditOutboxDeliveryService(outboxRepository, recordRepository);
    }

    private SecurityAuditOutbox outbox() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("occurredAt", "2026-08-15T00:00:00Z");
        payload.put("tenantId", "tenant-a");
        payload.put("clientId", "portal-client");
        payload.put("actorRef", "user-opaque-1");
        payload.put("correlationId", "request-1");
        payload.put("causationId", "prior-event-1");
        payload.put("attributes", java.util.Collections.singletonMap("policy_id", "public-client-pkce"));
        return new SecurityAuditOutbox()
                .setId(1L)
                .setEventId("event-1")
                .setSchemaVersion("1")
                .setEventType("POLICY_DENIED")
                .setResult("DENIED")
                .setStatus("PROCESSING")
                .setPayloadJson(JsonUtils.getJson().toJson(payload));
    }
}
