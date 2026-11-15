package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.sparkzxl.lock.LockInfo;
import com.github.sparkzxl.lock.LockTemplate;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationAttempt;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationDocument;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationReceipt;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationSnapshotBuilder;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPublicationTaskStatusEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssConfigPublicationRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssConfigPublication;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPublicationTarget;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTargetMapper;
import com.github.sparkzxl.oauth.sharedkernel.oauth.LockKeyDefinition;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 使用分布式锁串行分配版本和租约；锁释放延迟到事务完成后执行。
 *
 * @author zhouxinlei
 * @see OssPublicationQueue
 * @since 2026-10-06
 */
@Component
@RequiredArgsConstructor
public class DatabaseOssPublicationQueue implements OssPublicationQueue {

    private static final Duration LOCK_EXPIRE = Duration.ofMinutes(5);

    private static final Duration LOCK_ACQUIRE_TIMEOUT = Duration.ofSeconds(3);

    private final OssPublicationTargetMapper targets;

    private final OssConfigPublicationRepository tasks;

    private final OssPublicationSnapshotBuilder snapshots;

    private final DatabaseOssPublicationCatalog catalog;

    private final LockTemplate lockTemplate;

    /**
     * {@inheritDoc}
     */
    @Override
    public OssPublicationAttempt latestOpen(OssPublicationTargetDefinition definition) {
        OssConfigPublication task = tasks.getOne(
                Wrappers.<OssConfigPublication>lambdaQuery()
                        .eq(OssConfigPublication::getTargetId, definition.getScope().getTargetId())
                        .in(OssConfigPublication::getStatus,
                                OssPublicationTaskStatusEnum.PENDING.getCode(),
                                OssPublicationTaskStatusEnum.PUBLISHING.getCode(),
                                OssPublicationTaskStatusEnum.FAILED.getCode())
                        .orderByDesc(OssConfigPublication::getPublicationVersion)
                        .last("LIMIT 1"),
                false);
        if (task == null) {
            return null;
        }
        return new OssPublicationAttempt(
                task.getId(),
                task.getTargetId(),
                task.getPublicationVersion(),
                task.getFencingToken() == null ? 0L : task.getFencingToken(),
                "",
                task.getPayloadJson(),
                task.getPayloadSha256(),
                definition);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public OssPublicationReceipt enqueue(
            OssPublicationTargetDefinition definition, String requestId, String actor) {
        requireText(requestId, 64);
        requireText(actor, 128);
        OssPublicationTarget target = lock(definition);
        if (target == null) {
            throw new IllegalArgumentException("请先登记受控发布目标及范围");
        }
        OssPublicationTargetDefinition scoped =
                catalog.hydrate(target, definition.getEnvironment());
        OssConfigPublication existing = tasks.findRequest(target.getId(), requestId);
        if (existing != null) {
            return receipt(existing);
        }
        long version = Math.addExact(target.getLastAllocatedVersion(), 1);
        OssConfigPublication previous =
                target.getLastAllocatedVersion() == 0
                        ? null
                        : tasks.findVersion(target.getId(), target.getLastAllocatedVersion());
        if (target.getLastAllocatedVersion() > 0 && previous == null) {
            throw new IllegalStateException("OSS历史发布任务缺失");
        }
        OssPublicationDocument document =
                snapshots.build(
                        scoped, version, previous == null ? null : previous.getPayloadJson());
        OssConfigPublication task =
                new OssConfigPublication()
                        .setTargetId(target.getId())
                        .setRequestId(requestId)
                        .setSchemaVersion(2)
                        .setPublicationVersion(version)
                        .setPayloadJson(document.getPayload())
                        .setPayloadSha256(document.getSha256())
                        .setStatus(OssPublicationTaskStatusEnum.PENDING.getCode())
                        .setRetryCount(0)
                        .setFencingToken(0L)
                        .setCreatedAt(utc(Instant.now()))
                        .setCreatedBy(actor);
        updated(tasks.save(task));
        target.setLastAllocatedVersion(version);
        updatedTarget(target);
        tasks.supersedeOlder(
                target.getId(),
                version,
                OssPublicationTaskStatusEnum.SUPERSEDED.getCode(),
                OssPublicationTaskStatusEnum.PENDING.getCode(),
                OssPublicationTaskStatusEnum.PUBLISHING.getCode(),
                OssPublicationTaskStatusEnum.FAILED.getCode());
        return receipt(task);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public OssPublicationAttempt claim(
            OssPublicationTargetDefinition definition,
            String owner,
            Duration duration,
            Instant now) {
        requireText(owner, 128);
        if (duration == null
                || duration.isNegative()
                || duration.isZero()
                || duration.compareTo(Duration.ofMinutes(5)) > 0) {
            throw new IllegalArgumentException("OSS发布租约必须在0至5分钟内");
        }
        OssPublicationTarget target = lock(definition);
        if (target == null) {
            return null;
        }
        if (target.getLockedUntil() != null && target.getLockedUntil().isAfter(utc(now))) {
            return null;
        }
        OssConfigPublication task =
                tasks.findVersion(target.getId(), target.getLastAllocatedVersion());
        if (task == null
                || OssPublicationTaskStatusEnum.PUBLISHED.getCode().equals(task.getStatus())
                || OssPublicationTaskStatusEnum.SUPERSEDED.getCode().equals(task.getStatus())
                || task.getNextRetryAt() != null && task.getNextRetryAt().isAfter(utc(now))) {
            return null;
        }
        if (!OssPublicationTaskStatusEnum.PENDING.getCode().equals(task.getStatus())
                && !OssPublicationTaskStatusEnum.FAILED.getCode().equals(task.getStatus())
                && !OssPublicationTaskStatusEnum.PUBLISHING.getCode().equals(task.getStatus())) {
            throw new IllegalStateException("OSS发布任务状态非法");
        }
        long token = Math.addExact(target.getFencingToken(), 1);
        target.setFencingToken(token).setLockOwner(owner).setLockedUntil(utc(now.plus(duration)));
        task.setStatus(OssPublicationTaskStatusEnum.PUBLISHING.getCode())
                .setFencingToken(token)
                .setNextRetryAt(null);
        updatedTarget(target);
        updated(tasks.updateById(task));
        return new OssPublicationAttempt(
                task.getId(),
                target.getId(),
                task.getPublicationVersion(),
                token,
                owner,
                task.getPayloadJson(),
                task.getPayloadSha256(),
                definition);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean isCurrent(OssPublicationAttempt attempt, Instant now) {
        return current(lock(attempt.getTarget()), attempt, now);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean confirm(OssPublicationAttempt attempt, Instant now) {
        OssPublicationTarget target = lock(attempt.getTarget());
        if (!current(target, attempt, now)) {
            return false;
        }
        OssConfigPublication task = currentTask(attempt);
        task.setStatus(OssPublicationTaskStatusEnum.PUBLISHED.getCode())
                .setPublishedAt(utc(now))
                .setErrorCode(null);
        target.setLastVerifiedVersion(attempt.getPublicationVersion())
                .setLastVerifiedDigest(attempt.getSha256())
                .setLockOwner(null)
                .setLockedUntil(null);
        updated(tasks.updateById(task));
        updatedTarget(target);
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void fail(
            OssPublicationAttempt attempt, String errorCode, Instant nextRetryAt, Instant now) {
        if (errorCode == null
                || !errorCode.matches("[A-Z][A-Z0-9_]{0,63}")
                || !nextRetryAt.isAfter(now)) {
            throw new IllegalArgumentException("OSS发布重试参数非法");
        }
        OssPublicationTarget target = lock(attempt.getTarget());
        if (!current(target, attempt, now)) {
            return;
        }
        OssConfigPublication task = currentTask(attempt);
        task.setStatus(OssPublicationTaskStatusEnum.FAILED.getCode())
                .setErrorCode(errorCode)
                .setNextRetryAt(utc(nextRetryAt))
                .setRetryCount(Math.addExact(task.getRetryCount(), 1));
        target.setLockOwner(null).setLockedUntil(null);
        updated(tasks.updateById(task));
        updatedTarget(target);
    }

    private OssConfigPublication currentTask(OssPublicationAttempt attempt) {
        OssConfigPublication task =
                tasks.findVersion(attempt.getTargetId(), attempt.getPublicationVersion());
        if (task == null
                || !Objects.equals(task.getId(), attempt.getTaskId())
                || !Objects.equals(task.getFencingToken(), attempt.getFencingToken())
                || !OssPublicationTaskStatusEnum.PUBLISHING.getCode().equals(task.getStatus())
                || !attempt.getSha256().equals(task.getPayloadSha256())) {
            throw new IllegalStateException("OSS发布任务租约不一致");
        }
        return task;
    }

    private OssPublicationTarget lock(OssPublicationTargetDefinition definition) {
        LockInfo lockInfo = lockTemplate.lock(
                targetLockKey(definition),
                LOCK_EXPIRE.toMillis(),
                LOCK_ACQUIRE_TIMEOUT.toMillis());
        if (lockInfo == null) {
            throw new IllegalStateException("OSS发布目标锁获取超时");
        }
        boolean deferredRelease = registerRelease(lockInfo);
        try {
            return targets.selectList(Wrappers.<OssPublicationTarget>lambdaQuery()
                            .eq(OssPublicationTarget::getNamespaceId, definition.getNamespaceId())
                            .eq(OssPublicationTarget::getGroupName, definition.getGroupName())
                            .eq(OssPublicationTarget::getDataId, definition.getDataId())
                            .orderByAsc(OssPublicationTarget::getId))
                    .stream()
                    .findFirst()
                    .orElse(null);
        } catch (RuntimeException failure) {
            if (!deferredRelease) {
                lockTemplate.releaseLock(lockInfo);
            }
            throw failure;
        }
    }

    private boolean registerRelease(LockInfo lockInfo) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            lockTemplate.releaseLock(lockInfo);
            return true;
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        lockTemplate.releaseLock(lockInfo);
                    }
                });
        return true;
    }

    private static String targetLockKey(OssPublicationTargetDefinition definition) {
        return LockKeyDefinition.OSS_PUBLICATION_TARGET_PREFIX + definition.getNamespaceId()
                + ":" + definition.getGroupName()
                + ":" + definition.getDataId();
    }

    private void updatedTarget(OssPublicationTarget target) {
        Long expectedVersion = target.getVersion();
        if (expectedVersion == null) {
            throw new IllegalStateException("OSS发布目标乐观锁缺失");
        }
        updated(targets.update(null, Wrappers.<OssPublicationTarget>lambdaUpdate()
                .set(OssPublicationTarget::getLastAllocatedVersion, target.getLastAllocatedVersion())
                .set(OssPublicationTarget::getLastVerifiedVersion, target.getLastVerifiedVersion())
                .set(OssPublicationTarget::getLastVerifiedDigest, target.getLastVerifiedDigest())
                .set(OssPublicationTarget::getFencingToken, target.getFencingToken())
                .set(OssPublicationTarget::getLockOwner, target.getLockOwner())
                .set(OssPublicationTarget::getLockedUntil, target.getLockedUntil())
                .setSql("version=version+1")
                .eq(OssPublicationTarget::getId, target.getId())
                .eq(OssPublicationTarget::getVersion, expectedVersion)));
        target.setVersion(expectedVersion + 1);
    }

    private static boolean current(
            OssPublicationTarget target, OssPublicationAttempt attempt, Instant now) {
        return target != null
                && Objects.equals(target.getId(), attempt.getTargetId())
                && Objects.equals(target.getLastAllocatedVersion(), attempt.getPublicationVersion())
                && Objects.equals(target.getFencingToken(), attempt.getFencingToken())
                && Objects.equals(target.getLockOwner(), attempt.getOwner())
                && target.getLockedUntil() != null
                && target.getLockedUntil().isAfter(utc(now));
    }

    private static OssPublicationReceipt receipt(OssConfigPublication task) {
        return new OssPublicationReceipt(
                task.getId(), task.getPublicationVersion(), task.getStatus());
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static void requireText(String value, int max) {
        if (value == null || value.trim().isEmpty() || value.length() > max) {
            throw new IllegalArgumentException("OSS发布标识非法");
        }
    }

    private static void updated(int count) {
        if (count != 1) {
            throw new IllegalStateException("OSS发布持久化失败");
        }
    }

    private static void updated(boolean saved) {
        if (!saved) {
            throw new IllegalStateException("OSS发布持久化失败");
        }
    }
}
