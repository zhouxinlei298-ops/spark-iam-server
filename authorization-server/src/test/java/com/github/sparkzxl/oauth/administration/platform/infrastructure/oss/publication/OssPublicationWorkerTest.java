package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationAttempt;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTransport;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 发布CAS、过期租约和远端成功后的幂等恢复测试。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssPublicationWorkerTest {

    private final Instant now = Instant.parse("2026-10-06T00:00:00Z");

    private final OssPublicationTargetDefinition target =
            new OssPublicationTargetDefinition("ns", "group", "test");

    private final OssPublicationQueue queue = mock(OssPublicationQueue.class);

    private final OssPublicationTransport transport = mock(OssPublicationTransport.class);

    private final String payload = document(2, now.plusSeconds(3600));

    private final String digest = new OssSnapshotCodec().decode(payload, "test", now).getSha256();

    private final OssPublicationAttempt attempt =
            new OssPublicationAttempt(1, 2, 2, 3, "worker", payload, digest, target);

    @Test
    void absenceNeverUsesUnconditionalPublish() throws Exception {
        claim();
        when(transport.read(target)).thenReturn(null);
        worker().runOnce();
        verify(queue).fail(eq(attempt), eq("BOOTSTRAP_REQUIRED"), any(), eq(now));
        verify(transport, never()).compareAndSet(any(), any(), any());
    }

    @Test
    void remoteSuccessBeforeDatabaseFailureRecoversWithoutRepublishing() throws Exception {
        claim();
        when(transport.read(target)).thenReturn(payload);
        worker().runOnce();
        verify(queue).confirm(attempt, now);
        verify(transport, never()).compareAndSet(any(), any(), any());
    }

    @Test
    void laterRemoteVersionCannotBeOverwritten() throws Exception {
        claim();
        when(transport.read(target)).thenReturn(document(3, now.plusSeconds(3600)));
        worker().runOnce();
        verify(queue).fail(eq(attempt), eq("REMOTE_VERSION_AHEAD"), any(), eq(now));
        verify(transport, never()).compareAndSet(any(), any(), any());
    }

    @Test
    void staleLeaseCannotPublish() throws Exception {
        claim();
        when(transport.read(target)).thenReturn(document(1, now.minusSeconds(1)));
        when(queue.isCurrent(attempt, now)).thenReturn(false);
        worker().runOnce();
        verify(transport, never()).compareAndSet(any(), any(), any());
    }

    @Test
    void casConflictCannotBeConfirmed() throws Exception {
        claim();
        when(transport.read(target)).thenReturn(document(1, now.plusSeconds(3600)));
        when(queue.isCurrent(attempt, now)).thenReturn(true);
        when(transport.compareAndSet(eq(target), eq(payload), matches("[0-9a-f]{32}")))
                .thenReturn(false);
        worker().runOnce();
        verify(queue).fail(eq(attempt), eq("REMOTE_CAS_CONFLICT"), any(), eq(now));
        verify(queue, never()).confirm(any(), any());
    }

    @Test
    void expiredRemoteCanBeRenewedOnlyThroughCasAndVerifiedReadback() throws Exception {
        claim();
        when(transport.read(target)).thenReturn(document(1, now.minusSeconds(1)), payload);
        when(queue.isCurrent(attempt, now)).thenReturn(true);
        when(transport.compareAndSet(eq(target), eq(payload), matches("[0-9a-f]{32}")))
                .thenReturn(true);
        assertThat(worker().runOnce()).isTrue();
        verify(queue).confirm(attempt, now);
    }

    @Test
    void readbackMismatchNeverConfirmsPublication() throws Exception {
        claim();
        String old = document(1, now.plusSeconds(3600));
        when(transport.read(target)).thenReturn(old);
        when(queue.isCurrent(attempt, now)).thenReturn(true);
        when(transport.compareAndSet(eq(target), eq(payload), anyString())).thenReturn(true);
        worker().runOnce();
        verify(queue).fail(eq(attempt), eq("REMOTE_READBACK_MISMATCH"), any(), eq(now));
        verify(queue, never()).confirm(any(), any());
    }

    private void claim() {
        when(queue.claim(eq(target), eq("worker"), any(), eq(now))).thenReturn(attempt);
    }

    private OssPublicationWorker worker() {
        return new OssPublicationWorker(
                queue, transport, target, Clock.fixed(now, ZoneOffset.UTC), "worker");
    }

    private static String document(long version, Instant expires) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", 2);
        root.put("serviceCode", "test-service");
        root.put("tenantScope", "ALL");
        root.put("tenantIds", java.util.Collections.emptyList());
        root.put("publicationVersion", version);
        root.put("environment", "test");
        root.put("validUntil", expires.toString());
        root.put("configs", Collections.emptyList());
        root.put("bindings", Collections.emptyList());
        return new OssSnapshotCodec().encode(root);
    }
}
