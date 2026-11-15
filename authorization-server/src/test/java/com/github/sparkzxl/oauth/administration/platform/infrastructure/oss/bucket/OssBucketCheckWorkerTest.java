package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket;

import java.time.*;
import com.github.sparkzxl.oauth.administration.authentication.application.model.*;
import com.github.sparkzxl.oauth.administration.oauth.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.*;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

/**
 * 异步检查只消费领取快照，远端成功后DB失败可由租约恢复。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssBucketCheckWorkerTest {
    private final OssBucketCheckQueue queue = mock(OssBucketCheckQueue.class);
    private final OssBucketInspection inspection = mock(OssBucketInspection.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-10-06T00:00:00Z"), ZoneOffset.UTC);
    private final OssBucketCheckWorker worker =
            new OssBucketCheckWorker(queue, inspection, clock, "instance");

    @Test
    void noTaskDoesNotOpenProviderClient() {
        worker.runOnce();
        verifyNoInteractions(inspection);
    }

    @Test
    void executesFixedSnapshotAndCompletesWithSameFence() {
        OssStorageDefinition configuration =
                OssStorageDefinition.builder().clientId("fixed").revision(4).build();
        OssBucketCheckAttempt attempt =
                new OssBucketCheckAttempt(1, 9, "instance", "VERIFY_BUCKET", configuration);
        OssBucketCheckResult result =
                new OssBucketCheckResult(
                        "SUCCEEDED", "SUPPORTED", true, true, false, "NOT_INTEGRATED", null);
        when(queue.claim("instance", clock.instant())).thenReturn(attempt);
        when(inspection.inspect(configuration, "VERIFY_BUCKET")).thenReturn(result);
        worker.runOnce();
        verify(queue).complete(attempt, result, clock.instant());
        verify(inspection, times(1)).inspect(configuration, "VERIFY_BUCKET");
    }

    @Test
    void providerFailureIsPersistedWithoutOriginalException() {
        OssBucketCheckAttempt attempt =
                new OssBucketCheckAttempt(
                        1, 9, "instance", "CONNECT", OssStorageDefinition.builder().build());
        when(queue.claim("instance", clock.instant())).thenReturn(attempt);
        when(inspection.inspect(any(), any()))
                .thenThrow(new RuntimeException("sensitive-provider-response"));
        worker.runOnce();
        verify(queue)
                .complete(
                        eq(attempt),
                        argThat(
                                result ->
                                        "PROVIDER_CHECK_FAILED".equals(result.getErrorCode())
                                                && !result.toString().contains("sensitive")),
                        eq(clock.instant()));
    }
}
