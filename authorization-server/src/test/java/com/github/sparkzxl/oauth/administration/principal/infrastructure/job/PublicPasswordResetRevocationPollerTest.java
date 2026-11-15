package com.github.sparkzxl.oauth.administration.principal.infrastructure.job;

import java.time.Clock;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicPasswordResetRevocationMapper;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PublicPasswordResetRevocationPollerTest {
    @Test
    void unavailableDoesNotScanAndRegistersConfiguredFixedDelay() {
        PublicPasswordResetRevocationDispatcher dispatcher = mock(PublicPasswordResetRevocationDispatcher.class);
        PublicPasswordResetRevocationMapper mapper = mock(PublicPasswordResetRevocationMapper.class);
        PublicPasswordResetRevocationProperties properties = new PublicPasswordResetRevocationProperties();
        PublicPasswordResetRevocationPoller poller = new PublicPasswordResetRevocationPoller(dispatcher, mapper, properties, Clock.systemUTC());
        try {
            ScheduledTaskRegistrar registrar = new ScheduledTaskRegistrar();
            poller.configureTasks(registrar);
            assertThat(registrar.getFixedDelayTaskList()).hasSize(1);
            assertThat(registrar.getFixedDelayTaskList().get(0).getInterval()).isEqualTo(5000);
            poller.poll();
            verifyNoInteractions(mapper);
        } finally { poller.close(); }
    }

    @Test
    void busyWorkerDoesNotBlockTriggerOrQueueAndItemFailureDoesNotStopBatch() throws Exception {
        PublicPasswordResetRevocationDispatcher dispatcher = mock(PublicPasswordResetRevocationDispatcher.class);
        when(dispatcher.available()).thenReturn(true);
        PublicPasswordResetRevocationMapper mapper = mock(PublicPasswordResetRevocationMapper.class);
        PublicPasswordResetRevocation a = key("tenant-a", "a");
        PublicPasswordResetRevocation b = key("tenant-b", "b");
        when(mapper.scanDue(anyLong(), eq(""), eq(""), eq(20))).thenReturn(Arrays.asList(a, b));
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch second = new CountDownLatch(1);
        doAnswer(call -> { started.countDown(); release.await(5, TimeUnit.SECONDS); throw new IllegalStateException("test"); })
                .when(dispatcher).dispatch("tenant-a", "a");
        doAnswer(call -> { second.countDown(); return PublicPasswordResetRevocationDispatcher.Outcome.COMPLETED; })
                .when(dispatcher).dispatch("tenant-b", "b");
        PublicPasswordResetRevocationPoller poller = new PublicPasswordResetRevocationPoller(dispatcher, mapper,
                new PublicPasswordResetRevocationProperties(), Clock.systemUTC());
        try {
            poller.poll();
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            for (int i = 0; i < 20; i++) { poller.poll(); }
            verify(mapper, times(1)).scanDue(anyLong(), anyString(), anyString(), anyInt());
            release.countDown();
            assertThat(second.await(5, TimeUnit.SECONDS)).isTrue();
        } finally { release.countDown(); poller.close(); }
    }

    @Test
    void cursorAdvancesPastFailedItemAndWrapsAfterEmptyBatch() throws Exception {
        PublicPasswordResetRevocationDispatcher dispatcher = mock(PublicPasswordResetRevocationDispatcher.class);
        when(dispatcher.available()).thenReturn(true);
        PublicPasswordResetRevocationMapper mapper = mock(PublicPasswordResetRevocationMapper.class);
        when(mapper.scanDue(anyLong(), eq(""), eq(""), eq(20))).thenReturn(Collections.singletonList(key("tenant-a", "a")));
        when(mapper.scanDue(anyLong(), eq("tenant-a"), eq("a"), eq(20))).thenReturn(Collections.emptyList());
        doThrow(new IllegalArgumentException("bad persisted key")).when(dispatcher).dispatch("tenant-a", "a");
        PublicPasswordResetRevocationPoller poller = new PublicPasswordResetRevocationPoller(dispatcher, mapper,
                new PublicPasswordResetRevocationProperties(), Clock.systemUTC());
        try {
            // 重复触发可丢弃；等到相应扫描发生，避免假定 worker 完成时机。
            for (int i = 0; i < 100; i++) {
                poller.poll();
                Thread.sleep(10);
                if (mockingDetails(mapper).getInvocations().size() >= 3) { break; }
            }
            verify(mapper, atLeastOnce()).scanDue(anyLong(), eq("tenant-a"), eq("a"), eq(20));
            verify(mapper, atLeast(2)).scanDue(anyLong(), eq(""), eq(""), eq(20));
        } finally { poller.close(); }
    }

    private PublicPasswordResetRevocation key(String tenant, String flow) {
        PublicPasswordResetRevocation row = new PublicPasswordResetRevocation();
        row.setTenantId(tenant);
        row.setFlowId(flow);
        return row;
    }
}
