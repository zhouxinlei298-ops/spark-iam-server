package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.catalog;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.SecurityAuditOutboxDeliveryService;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.SecurityAuditOutboxDeliveryService;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.SecurityAuditOutboxRepository;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.SecurityAuditRecordRepository;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.config.SecurityAuditProperties;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.SecurityAuditOutbox;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.SecurityAuditRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 安全审计发件箱Poller测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class SecurityAuditOutboxPollerTest {

    @Mock
    private SecurityAuditOutboxRepository outboxRepository;
    @Mock
    private SecurityAuditOutboxDeliveryService deliveryService;
    @Mock
    private SecurityAuditRecordRepository recordRepository;

    @Test
    void failedDeliveryIsRetriedAndEventuallyDeadLettered() {
        SecurityAuditOutbox candidate = new SecurityAuditOutbox()
                .setId(1L).setEventId("event-1").setStatus("PENDING").setRetryCount(0);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(
                Collections.singletonList(candidate), Collections.<SecurityAuditOutbox>emptyList());
        when(outboxRepository.update(any(UpdateWrapper.class))).thenReturn(true);
        org.mockito.Mockito.doThrow(new IllegalStateException("audit store unavailable"))
                .when(deliveryService).deliver(candidate);

        poller(3).pollPendingEvents();

        verify(deliveryService).deliver(candidate);
        verify(outboxRepository, times(2)).update(any(UpdateWrapper.class));
        verify(outboxRepository, never()).count(any(Wrapper.class));
    }

    @Test
    void failedDeliveryAtRetryLimitIncrementsDeadLetterMetrics() {
        SecurityAuditOutbox candidate = new SecurityAuditOutbox()
                .setId(1L).setEventId("event-1").setStatus("PENDING").setRetryCount(2);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(
                Collections.singletonList(candidate), Collections.<SecurityAuditOutbox>emptyList());
        when(outboxRepository.update(any(UpdateWrapper.class))).thenReturn(true);
        org.mockito.Mockito.doThrow(new IllegalStateException("audit store unavailable"))
                .when(deliveryService).deliver(candidate);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        poller(3, registry).pollPendingEvents();

        assertEquals(1D, registry.get("apollo.iam_security_audit.outbox.delivery_failed").counter().count());
        assertEquals(1D, registry.get("apollo.iam_security_audit.outbox.dead_lettered").counter().count());
        assertEquals(0D, registry.get("apollo.iam_security_audit.outbox.delivered").counter().count());
    }

    @Test
    void staleProcessingClaimIsRecoveredForAnotherDeliveryAttempt() {
        SecurityAuditOutbox stale = new SecurityAuditOutbox()
                .setId(2L).setEventId("event-2").setStatus("PROCESSING").setRetryCount(1);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(
                Collections.<SecurityAuditOutbox>emptyList(), Collections.singletonList(stale));
        when(outboxRepository.update(any(UpdateWrapper.class))).thenReturn(true);

        poller(3).pollPendingEvents();

        verify(deliveryService).deliver(stale);
    }

    @Test
    void successfulDeliveryAndBacklogAreExposedWithLowCardinalityMetrics() {
        SecurityAuditOutbox candidate = new SecurityAuditOutbox()
                .setId(3L).setEventId("event-3").setStatus("PENDING").setRetryCount(0);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(
                Collections.singletonList(candidate), Collections.<SecurityAuditOutbox>emptyList());
        when(outboxRepository.update(any(UpdateWrapper.class))).thenReturn(true);
        when(outboxRepository.count(any(Wrapper.class))).thenReturn(0L, 2L, 1L, 3L);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        poller(3, registry).pollPendingEvents();

        assertEquals(1D, registry.get("apollo.iam_security_audit.outbox.delivered").counter().count());
        assertEquals(0D, registry.get("apollo.iam_security_audit.outbox.delivery_failed").counter().count());
        assertEquals(0D, registry.get("apollo.iam_security_audit.outbox.pending").gauge().value());
        assertEquals(2D, registry.get("apollo.iam_security_audit.outbox.retry").gauge().value());
        assertEquals(1D, registry.get("apollo.iam_security_audit.outbox.processing").gauge().value());
        assertEquals(3D, registry.get("apollo.iam_security_audit.outbox.dead_letter").gauge().value());
    }

    @Test
    void metricsRefreshFailureDoesNotBlockDelivery() {
        SecurityAuditOutbox candidate = new SecurityAuditOutbox()
                .setId(4L).setEventId("event-4").setStatus("PENDING").setRetryCount(0);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(
                Collections.singletonList(candidate), Collections.<SecurityAuditOutbox>emptyList());
        when(outboxRepository.update(any(UpdateWrapper.class))).thenReturn(true);
        when(outboxRepository.count(any(Wrapper.class))).thenThrow(new IllegalStateException("metrics unavailable"));
        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        poller(3, registry).pollPendingEvents();

        verify(deliveryService).deliver(candidate);
        assertEquals(1D, registry.get("apollo.iam_security_audit.outbox.delivered").counter().count());
        assertEquals(1D, registry.get("apollo.iam_security_audit.outbox.metrics_refresh_failed").counter().count());
        assertEquals(0D, registry.get("apollo.iam_security_audit.outbox.pending").gauge().value());
    }

    @Test
    void failureStateUpdateFailureIsNotIgnored() {
        SecurityAuditOutbox candidate = new SecurityAuditOutbox()
                .setId(5L).setEventId("event-5").setStatus("PENDING").setRetryCount(0);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(
                Collections.singletonList(candidate), Collections.<SecurityAuditOutbox>emptyList());
        when(outboxRepository.update(any(UpdateWrapper.class))).thenReturn(true, false);
        org.mockito.Mockito.doThrow(new IllegalStateException("audit store unavailable"))
                .when(deliveryService).deliver(candidate);

        assertThrows(IllegalStateException.class, () -> poller(3).pollPendingEvents());
    }

    private SecurityAuditOutboxPoller poller(int maxAttempts) {
        SecurityAuditProperties properties = new SecurityAuditProperties();
        properties.setPollBatchSize(10);
        properties.setMaxRetryAttempts(maxAttempts);
        properties.setRetryDelaySeconds(1);
        return poller(maxAttempts, null);
    }

    @SuppressWarnings("unchecked")
    private SecurityAuditOutboxPoller poller(int maxAttempts, MeterRegistry registry) {
        ObjectProvider<MeterRegistry> provider = org.mockito.Mockito.mock(ObjectProvider.class);
        org.mockito.Mockito.when(provider.getIfAvailable()).thenReturn(registry);
        SecurityAuditProperties properties = new SecurityAuditProperties();
        properties.setPollBatchSize(10);
        properties.setMaxRetryAttempts(maxAttempts);
        properties.setRetryDelaySeconds(1);
        return new SecurityAuditOutboxPoller(outboxRepository, deliveryService, properties, provider);
    }

    @Test
    void successfulDeliveryRequiresTheOriginalClaim() {
        SecurityAuditOutbox claimed = validOutbox()
                .setId(9L).setEventId("event-9").setStatus("PROCESSING")
                .setClaimedAt(LocalDateTime.of(2026, 10, 8, 0, 0));
        when(recordRepository.count(any(Wrapper.class))).thenReturn(0L);
        when(recordRepository.save(any(SecurityAuditRecord.class))).thenReturn(true);
        when(outboxRepository.update(any(UpdateWrapper.class))).thenReturn(true);

        new SecurityAuditOutboxDeliveryService(outboxRepository, recordRepository).deliver(claimed);

        ArgumentCaptor<UpdateWrapper<SecurityAuditOutbox>> captor =
                ArgumentCaptor.forClass((Class) UpdateWrapper.class);
        verify(outboxRepository).update(captor.capture());
        assertTrue(captor.getValue().getSqlSegment().contains("claimed_at"));
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue(claimed.getClaimedAt()));
    }

    private static SecurityAuditOutbox validOutbox() {
        return new SecurityAuditOutbox()
                .setSchemaVersion("1")
                .setEventType("LOGIN_SUCCESS")
                .setResult("SUCCESS")
                .setPayloadJson("{\"occurredAt\":\"2026-10-08T00:00:00Z\",\"tenantId\":\"tenant-a\","
                        + "\"clientId\":\"client-a\",\"actorRef\":\"user-1\",\"correlationId\":\"corr-1\","
                        + "\"causationId\":\"cause-1\",\"attributes\":{}}");
    }
}
