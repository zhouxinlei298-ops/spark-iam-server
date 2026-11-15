package com.github.sparkzxl.oauth.administration.platform.infrastructure.catalog;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import java.time.LocalDateTime;
import java.util.Collections;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventType;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowMetricsRecorder;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.FlowEventOutboxRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.FlowEventOutbox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Flow 事件 outbox 必须通过原子认领避免多实例重复处理。
 *
 * @author zhouxinlei
 * @since 2026-08-22
 */
@ExtendWith(MockitoExtension.class)
class FlowEventOutboxPollerTest {

    @BeforeAll
    static void initializeMybatisPlusEntityMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                FlowEventOutbox.class);
    }

    @Mock
    private FlowEventOutboxRepository outboxRepository;
    @Mock
    private FlowResolutionCache cache;

    @Test
    void successfulClaimProcessesEventAndMarksItSent() {
        FlowEventOutbox event = event("PENDING", 0, null);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(event));
        when(outboxRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);

        poller().pollPendingEvents();

        ArgumentCaptor<LambdaUpdateWrapper<FlowEventOutbox>> updates = updateCaptor();
        verify(outboxRepository, times(2)).update(updates.capture());
        assertTrue(updates.getAllValues().get(0).getSqlSet().contains("claimed_at"));
        assertTrue(updates.getAllValues().get(1).getSqlSet().contains("sent_at"));
        verify(cache).invalidatePointer(FlowResolutionCache.pointerKeyPlatformDefault("browser"));
    }

    @Test
    void lostClaimDoesNotProcessTheSameEvent() {
        FlowEventOutbox event = event("PENDING", 0, null);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(event));
        when(outboxRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(false);

        poller().pollPendingEvents();

        verify(cache, never()).invalidatePointer(any(String.class));
        verify(outboxRepository, times(1)).update(any(LambdaUpdateWrapper.class));
    }

    @Test
    void processingFailureReleasesClaimAndIncrementsRetry() {
        FlowEventOutbox event = event("PENDING", 0, null);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(event));
        when(outboxRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);
        doThrow(new IllegalStateException("cache unavailable"))
                .when(cache).invalidatePointer(FlowResolutionCache.pointerKeyPlatformDefault("browser"));

        poller().pollPendingEvents();

        ArgumentCaptor<LambdaUpdateWrapper<FlowEventOutbox>> updates = updateCaptor();
        verify(outboxRepository, times(2)).update(updates.capture());
        assertTrue(updates.getAllValues().get(1).getSqlSet().contains("retry_count"));
        assertTrue(updates.getAllValues().get(1).getParamNameValuePairs().containsValue(1));
    }

    @Test
    void staleProcessingClaimKeepsItsOriginalClaimTimestampInCompareAndSet() {
        LocalDateTime claimedAt = LocalDateTime.now().minusMinutes(10);
        FlowEventOutbox event = event("PROCESSING", 2, claimedAt);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(event));
        when(outboxRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);

        poller().pollPendingEvents();

        ArgumentCaptor<LambdaUpdateWrapper<FlowEventOutbox>> updates = updateCaptor();
        verify(outboxRepository, times(2)).update(updates.capture());
        assertTrue(updates.getAllValues().get(0).getSqlSegment().contains("claimed_at"));
        assertTrue(updates.getAllValues().get(0).getSqlSegment().contains("claimed_at"));
        assertNotEquals(claimedAt, event.getClaimedAt());
        assertTrue(updates.getAllValues().get(1).getSqlSegment().contains("claimed_at"));
    }

    @Test
    void retryLimitMarksEventFailedAndRecordsValidationFailure() {
        FlowEventOutbox event = event("PENDING", 9, null);
        when(outboxRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(event));
        when(outboxRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);
        doThrow(new IllegalStateException("cache unavailable"))
                .when(cache).invalidatePointer(FlowResolutionCache.pointerKeyPlatformDefault("browser"));
        FlowMetricsRecorder metricsRecorder = mock(FlowMetricsRecorder.class);

        new FlowEventOutboxPoller(outboxRepository, cache, metricsRecorder).pollPendingEvents();

        ArgumentCaptor<LambdaUpdateWrapper<FlowEventOutbox>> updates = updateCaptor();
        verify(outboxRepository, times(2)).update(updates.capture());
        assertTrue(updates.getAllValues().get(1).getSqlSet().contains("status"));
        assertTrue(updates.getAllValues().get(1).getSqlSegment().contains("claimed_at"));
        verify(metricsRecorder).recordValidationFailure("outbox-max-retries-exceeded");
    }

    private FlowEventOutboxPoller poller() {
        return new FlowEventOutboxPoller(outboxRepository, cache, mock(FlowMetricsRecorder.class));
    }

    private static FlowEventOutbox event(String status, int retryCount, LocalDateTime claimedAt) {
        return new FlowEventOutbox()
                .setId(1L)
                .setEventType(FlowEventType.PLATFORM_FLOW_PUBLISHED.value())
                .setAggregateId("browser")
                .setStatus(status)
                .setRetryCount(retryCount)
                .setClaimedAt(claimedAt)
                .setPayload("{\"flowType\":\"browser\",\"flowKey\":\"browser-default\"}");
    }


    @SuppressWarnings({"unchecked", "rawtypes"})
    private ArgumentCaptor<LambdaUpdateWrapper<FlowEventOutbox>> updateCaptor() {
        return ArgumentCaptor.forClass((Class) LambdaUpdateWrapper.class);
    }
}
