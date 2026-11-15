package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.lock.LockInfo;
import com.github.sparkzxl.lock.LockTemplate;
import java.time.*;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.*;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPublicationTaskStatusEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssConfigPublicationRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.*;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.*;
import com.github.sparkzxl.oauth.sharedkernel.oauth.LockKeyDefinition;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 目标内单调版本、租约恢复与旧工作实例确认拒绝测试。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class DatabaseOssPublicationQueueTest {

    static {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OssPublicationTarget.class);
    }

    private final Instant now = Instant.parse("2026-10-06T00:00:00Z");
    private final OssPublicationTargetDefinition definition =
            new OssPublicationTargetDefinition("ns", "group", "test");
    private final OssPublicationTargetMapper targets = mock(OssPublicationTargetMapper.class);
    private final OssConfigPublicationRepository tasks = mock(OssConfigPublicationRepository.class);
    private final OssPublicationSnapshotBuilder snapshots =
            mock(OssPublicationSnapshotBuilder.class);
    private final DatabaseOssPublicationCatalog catalog = mock(DatabaseOssPublicationCatalog.class);
    private final LockTemplate lockTemplate = mock(LockTemplate.class);
    private LockInfo lockInfo;
    private final DatabaseOssPublicationQueue queue =
            new DatabaseOssPublicationQueue(targets, tasks, snapshots, catalog, lockTemplate);
    private final OssPublicationTarget target =
            new OssPublicationTarget()
                    .setId(2L)
                    .setLastAllocatedVersion(4L)
                    .setLastVerifiedVersion(0L)
                    .setFencingToken(7L)
                    .setVersion(9L);

    @Test
    void idempotentRequestDoesNotAllocateOrRebuild() {
        lock();
        when(tasks.findRequest(2, "request"))
                .thenReturn(
                        new OssConfigPublication()
                                .setId(1L)
                                .setPublicationVersion(4L)
                                .setStatus("PENDING"));
        assertThat(queue.enqueue(definition, "request", "actor").getPublicationVersion())
                .isEqualTo(4);
        verify(lockTemplate).releaseLock(lockInfo);
        verifyNoInteractions(snapshots);
        verify(targets, never()).updateById(any());
    }

    @Test
    void allocationBuildsOnceAndSupersedesOlderTasks() {
        lock();
        when(tasks.findVersion(2, 4))
                .thenReturn(new OssConfigPublication().setPayloadJson("previous"));
        when(snapshots.build(definition, 5, "previous"))
                .thenReturn(new OssPublicationDocument("document", digest()));
        when(tasks.save(any()))
                .thenAnswer(
                        call -> {
                            ((OssConfigPublication) call.getArgument(0)).setId(10L);
                            return Boolean.TRUE;
                        });
        when(targets.update(isNull(), any())).thenReturn(1);
        assertThat(queue.enqueue(definition, "request", "actor").getPublicationVersion())
                .isEqualTo(5);
        verify(snapshots, times(1)).build(definition, 5, "previous");
        verify(tasks).supersedeOlder(
                2,
                5,
                OssPublicationTaskStatusEnum.SUPERSEDED.getCode(),
                OssPublicationTaskStatusEnum.PENDING.getCode(),
                OssPublicationTaskStatusEnum.PUBLISHING.getCode(),
                OssPublicationTaskStatusEnum.FAILED.getCode());
    }

    @Test
    void activeLeaseCannotBeClaimedByAnotherInstance() {
        lock();
        target.setLockedUntil(utc(now.plusSeconds(20))).setLockOwner("old");
        assertThat(queue.claim(definition, "new", Duration.ofSeconds(60), now)).isNull();
        verify(tasks, never()).findVersion(anyLong(), anyLong());
    }

    @Test
    void expiredPublishingLeaseRecoversWithNewToken() {
        lock();
        target.setLockedUntil(utc(now.minusSeconds(1))).setLockOwner("old");
        when(tasks.findVersion(2, 4))
                .thenReturn(
                        new OssConfigPublication()
                                .setId(1L)
                                .setPublicationVersion(4L)
                                .setStatus("PUBLISHING")
                                .setPayloadJson("document")
                                .setPayloadSha256(digest()));
        when(targets.update(isNull(), any())).thenReturn(1);
        when(tasks.updateById(any())).thenReturn(Boolean.TRUE);
        OssPublicationAttempt recovered =
                queue.claim(definition, "new", Duration.ofSeconds(60), now);
        assertThat(recovered.getFencingToken()).isEqualTo(8);
        assertThat(recovered.getOwner()).isEqualTo("new");
    }

    @Test
    void supersededOrExpiredInstanceCannotConfirm() {
        lock();
        target.setLockedUntil(utc(now.plusSeconds(20))).setLockOwner("new").setFencingToken(8L);
        OssPublicationAttempt old =
                new OssPublicationAttempt(1, 2, 4, 7, "old", "document", digest(), definition);
        assertThat(queue.confirm(old, now)).isFalse();
        verify(tasks, never()).updateById(any());
        OssPublicationAttempt expired =
                new OssPublicationAttempt(1, 2, 4, 8, "new", "document", digest(), definition);
        assertThat(queue.confirm(expired, now.plusSeconds(20))).isFalse();
    }

    @Test
    void missingRegisteredTargetCannotBeImplicitlyCreated() {
        lockWithoutTarget();
        assertThatThrownBy(() -> queue.enqueue(definition, "first", "actor"))
                .isInstanceOf(IllegalArgumentException.class);
        verify(targets, never()).insert(any());
        verifyNoInteractions(tasks, snapshots);
    }

    @Test
    void pollingBeforeFirstConfigurationDoesNotCreateTargetOrContactExternalService() {
        lockWithoutTarget();
        assertThat(queue.claim(definition, "worker", Duration.ofSeconds(60), now)).isNull();
        verifyNoInteractions(tasks, snapshots);
        verify(targets, never()).insert(any());
    }

    private void lock() {
        when(catalog.hydrate(target, "test")).thenReturn(definition);
        lockInfo = new LockInfo(
                Thread.currentThread().getId(), LockKeyDefinition.OSS_PUBLICATION_TARGET_PREFIX, "value", 1L, 1L, 1,
                null, null);
        when(lockTemplate.lock(anyString(), anyLong(), anyLong())).thenReturn(lockInfo);
        when(targets.selectList(any())).thenReturn(java.util.Collections.singletonList(target));
    }

    private void lockWithoutTarget() {
        LockInfo lockInfo = new LockInfo(
                Thread.currentThread().getId(), LockKeyDefinition.OSS_PUBLICATION_TARGET_PREFIX, "value", 1L, 1L, 1,
                null, null);
        when(lockTemplate.lock(anyString(), anyLong(), anyLong())).thenReturn(lockInfo);
        when(targets.selectList(any())).thenReturn(java.util.Collections.emptyList());
    }

    private static LocalDateTime utc(Instant value) {
        return LocalDateTime.ofInstant(value, ZoneOffset.UTC);
    }

    private static String digest() {
        return String.join("", java.util.Collections.nCopies(64, "a"));
    }
}
