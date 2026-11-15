package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.job;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.function.Consumer;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.properties.IamObservabilityRetentionProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * IamObservabilityRetention定时任务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@ExtendWith(MockitoExtension.class)
class IamObservabilityRetentionJobTest {

    private static final Instant NOW = Instant.parse("2026-09-02T03:30:00Z");
    private static final LocalDateTime CUTOFF = LocalDateTime.of(2026, 8, 3, 3, 30);

    @Mock
    private IamObservabilityRetentionStore store;
    @Mock
    private IamObservabilityRetentionLease lease;

    @Test
    void hasExactlyOneConstructor() {
        assertEquals(1, IamObservabilityRetentionJob.class.getDeclaredConstructors().length);
    }

    @Test
    void deletesFullBatchesUntilTheFirstPartialBatch() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        when(lease.tryAcquire(eq("instance-a"), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(true);
        when(store.deleteOccurredBefore(CUTOFF, 1000)).thenReturn(1000, 1000, 7);

        job(properties(), registry).purgeExpiredEvents();

        verify(store, times(3)).deleteOccurredBefore(CUTOFF, 1000);
        verify(lease).release(eq("instance-a"), any(LocalDateTime.class));
        assertEquals(2007.0D, registry.get("apollo.iam_observability.retention_deleted").counter().count());
        assertEquals(0.0D, registry.get("apollo.iam_observability.retention_batch_limit_reached").counter().count());
    }

    @Test
    void doesNotDeleteWhenAnotherInstanceHoldsTheLease() {
        when(lease.tryAcquire(eq("instance-a"), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(false);

        job(properties(), new SimpleMeterRegistry()).purgeExpiredEvents();

        verify(store, never()).deleteOccurredBefore(any(LocalDateTime.class), eq(1000));
        verify(lease, never()).release(eq("instance-a"), any(LocalDateTime.class));
    }

    @Test
    void stopsAfterTheFirstEmptyBatch() {
        when(lease.tryAcquire(eq("instance-a"), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(true);
        when(store.deleteOccurredBefore(CUTOFF, 1000)).thenReturn(0);

        job(properties(), new SimpleMeterRegistry()).purgeExpiredEvents();

        verify(store).deleteOccurredBefore(CUTOFF, 1000);
    }

    @Test
    void recordsWhenTheConfiguredBatchLimitIsReached() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        when(lease.tryAcquire(eq("instance-a"), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(true);
        when(store.deleteOccurredBefore(CUTOFF, 1000)).thenReturn(1000);

        job(properties(), registry).purgeExpiredEvents();

        verify(store, times(10)).deleteOccurredBefore(CUTOFF, 1000);
        assertEquals(1.0D, registry.get("apollo.iam_observability.retention_batch_limit_reached").counter().count());
    }

    @Test
    void releasesTheLeaseAndCountsFailureWhenDeletionFails() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        when(lease.tryAcquire(eq("instance-a"), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(true);
        when(store.deleteOccurredBefore(CUTOFF, 1000)).thenThrow(new IllegalStateException("database unavailable"));

        job(properties(), registry).purgeExpiredEvents();

        verify(lease).release(eq("instance-a"), any(LocalDateTime.class));
        assertEquals(1.0D, registry.get("apollo.iam_observability.retention_failed").counter().count());
    }

    @Test
    void refusesToRunWhenConfigurationExceedsUpperBounds() {
        assertConfigurationRejected(properties ->
                properties.setDays(IamObservabilityRetentionProperties.MAX_DAYS + 1));
        assertConfigurationRejected(properties ->
                properties.setBatchSize(IamObservabilityRetentionProperties.MAX_BATCH_SIZE + 1));
        assertConfigurationRejected(properties ->
                properties.setMaxBatchesPerRun(IamObservabilityRetentionProperties.MAX_BATCHES_PER_RUN + 1));
        assertConfigurationRejected(properties ->
                properties.setLeaseSeconds(IamObservabilityRetentionProperties.MAX_LEASE_SECONDS + 1));
    }

    @Test
    void refusesToRunWhenConfigurationIsNotPositiveOrInstanceIdIsBlank() {
        assertConfigurationRejected(properties -> properties.setDays(0));
        assertConfigurationRejected(properties -> properties.setBatchSize(0));
        assertConfigurationRejected(properties -> properties.setMaxBatchesPerRun(0));
        assertConfigurationRejected(properties -> properties.setLeaseSeconds(0));
        assertConfigurationRejected(properties -> properties.setInstanceId(" "));
    }

    private void assertConfigurationRejected(Consumer<IamObservabilityRetentionProperties> mutation) {
        IamObservabilityRetentionProperties properties = properties();
        mutation.accept(properties);
        IamObservabilityRetentionStore rejectedStore = mock(IamObservabilityRetentionStore.class);
        IamObservabilityRetentionLease rejectedLease = mock(IamObservabilityRetentionLease.class);

        new IamObservabilityRetentionJob(rejectedStore, rejectedLease, properties,
                Clock.fixed(NOW, ZoneOffset.UTC), new SimpleMeterRegistry()).purgeExpiredEvents();

        verifyNoInteractions(rejectedStore, rejectedLease);
    }

    private IamObservabilityRetentionJob job(IamObservabilityRetentionProperties properties,
                                             SimpleMeterRegistry registry) {
        return new IamObservabilityRetentionJob(store, lease, properties,
                Clock.fixed(NOW, ZoneOffset.UTC), registry);
    }

    private IamObservabilityRetentionProperties properties() {
        IamObservabilityRetentionProperties properties = new IamObservabilityRetentionProperties();
        properties.setEnabled(true);
        properties.setDays(30);
        properties.setBatchSize(1000);
        properties.setMaxBatchesPerRun(10);
        properties.setLeaseSeconds(300);
        properties.setInstanceId("instance-a");
        return properties;
    }
}
