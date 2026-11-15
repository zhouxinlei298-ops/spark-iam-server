package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventType;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.FlowEventOutboxRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowEventOutbox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程事件发件箱Publisher测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@ExtendWith(MockitoExtension.class)
class FlowEventOutboxPublisherTest {

    @Mock
    private FlowEventOutboxRepository outboxRepository;

    @Test
    void writesTenantIdForTenantEvent() {
        new FlowEventOutboxPublisher(outboxRepository).publish(
                FlowEventType.TENANT_FLOW_PUBLISHED, "tenant-a", "tenant-a:browser",
                FlowEventOutboxPublisher.payload("tenantId", "tenant-a"));

        ArgumentCaptor<FlowEventOutbox> captor = ArgumentCaptor.forClass(FlowEventOutbox.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals("tenant-a", captor.getValue().getTenantId());
    }

    @Test
    void writesNullTenantIdForPlatformEvent() {
        new FlowEventOutboxPublisher(outboxRepository).publish(
                FlowEventType.PLATFORM_FLOW_PUBLISHED, null, "browser",
                FlowEventOutboxPublisher.payload("flowType", "browser"));

        ArgumentCaptor<FlowEventOutbox> captor = ArgumentCaptor.forClass(FlowEventOutbox.class);
        verify(outboxRepository).save(captor.capture());
        assertNull(captor.getValue().getTenantId());
    }

    @Test
    void propagatesOutboxPersistenceFailureForTransactionRollback() {
        when(outboxRepository.save(any())).thenThrow(new IllegalStateException("database unavailable"));

        assertThrows(IllegalStateException.class, () -> new FlowEventOutboxPublisher(outboxRepository)
                .publish(FlowEventType.PLATFORM_FLOW_PUBLISHED, null, "browser",
                        FlowEventOutboxPublisher.payload("flowType", "browser")));
    }
}
