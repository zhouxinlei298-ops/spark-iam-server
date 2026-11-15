package com.github.sparkzxl.oauth.protection.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkTaskStatus;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldBulkTaskRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTask;
import com.github.sparkzxl.oauth.protection.infrastructure.mapper.ProtectedFieldBulkTaskMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

/**
 * 受保护字段批量治理任务仓储实现。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
@Repository
public class ProtectedFieldBulkTaskRepositoryImpl
        extends ServiceImpl<ProtectedFieldBulkTaskMapper, ProtectedFieldBulkTask>
        implements ProtectedFieldBulkTaskRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean createIfAbsent(ProtectedFieldBulkTask task) {
        try {
            return save(task);
        } catch (DuplicateKeyException ignored) {
            return false;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtectedFieldBulkTask findByTaskId(String taskId) {
        return getOne(new LambdaQueryWrapper<ProtectedFieldBulkTask>()
                .eq(ProtectedFieldBulkTask::getTaskId, taskId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean claim(String taskId, String ownerInstance, String lockToken, LocalDateTime leaseUntil) {
        LocalDateTime now = LocalDateTime.now();
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTask>()
                .eq(ProtectedFieldBulkTask::getTaskId, taskId)
                .in(ProtectedFieldBulkTask::getStatus, claimableStatuses())
                .and(wrapper -> wrapper.isNull(ProtectedFieldBulkTask::getLeaseUntil)
                        .or().lt(ProtectedFieldBulkTask::getLeaseUntil, now))
                .set(ProtectedFieldBulkTask::getStatus, ProtectionBulkTaskStatus.RUNNING.getCode())
                .set(ProtectedFieldBulkTask::getOwnerInstance, ownerInstance)
                .set(ProtectedFieldBulkTask::getLockToken, lockToken)
                .set(ProtectedFieldBulkTask::getLeaseUntil, leaseUntil)
                .set(ProtectedFieldBulkTask::getStartedAt, now)
                .setSql("version = version + 1"));
        return affected == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean renewLease(String taskId, String ownerInstance, String lockToken, LocalDateTime leaseUntil) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTask>()
                .eq(ProtectedFieldBulkTask::getTaskId, taskId)
                .eq(ProtectedFieldBulkTask::getOwnerInstance, ownerInstance)
                .eq(ProtectedFieldBulkTask::getLockToken, lockToken)
                .gt(ProtectedFieldBulkTask::getLeaseUntil, LocalDateTime.now())
                .set(ProtectedFieldBulkTask::getLeaseUntil, leaseUntil)
                .setSql("version = version + 1"));
        return affected == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean releaseLease(String taskId, String ownerInstance, String lockToken, String status) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTask>()
                .eq(ProtectedFieldBulkTask::getTaskId, taskId)
                .eq(ProtectedFieldBulkTask::getOwnerInstance, ownerInstance)
                .eq(ProtectedFieldBulkTask::getLockToken, lockToken)
                .set(ProtectedFieldBulkTask::getStatus, status)
                .set(ProtectedFieldBulkTask::getOwnerInstance, null)
                .set(ProtectedFieldBulkTask::getLockToken, null)
                .set(ProtectedFieldBulkTask::getLeaseUntil, LocalDateTime.now())
                .setSql("version = version + 1"));
        return affected == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateStatus(String taskId, String expectedStatus, String targetStatus) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTask>()
                .eq(ProtectedFieldBulkTask::getTaskId, taskId)
                .eq(ProtectedFieldBulkTask::getStatus, expectedStatus)
                .set(ProtectedFieldBulkTask::getStatus, targetStatus)
                .setSql("version = version + 1"));
        return affected == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean cancel(String taskId, String expectedStatus, LocalDateTime finishedAt) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTask>()
                .eq(ProtectedFieldBulkTask::getTaskId, taskId)
                .eq(ProtectedFieldBulkTask::getStatus, expectedStatus)
                .set(ProtectedFieldBulkTask::getStatus, ProtectionBulkTaskStatus.CANCELLED.getCode())
                .set(ProtectedFieldBulkTask::getOwnerInstance, null)
                .set(ProtectedFieldBulkTask::getLockToken, null)
                .set(ProtectedFieldBulkTask::getLeaseUntil, finishedAt)
                .set(ProtectedFieldBulkTask::getFinishedAt, finishedAt)
                .set(ProtectedFieldBulkTask::getActiveScopeKey, null)
                .setSql("version = version + 1"));
        return affected == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ProtectedFieldBulkTask> listRecoverable(LocalDateTime now, int limit) {
        int bounded = Math.max(1, Math.min(limit, 200));
        return list(new LambdaQueryWrapper<ProtectedFieldBulkTask>()
                .in(ProtectedFieldBulkTask::getStatus, claimableStatuses())
                .and(wrapper -> wrapper.isNull(ProtectedFieldBulkTask::getLeaseUntil)
                        .or().lt(ProtectedFieldBulkTask::getLeaseUntil, now))
                .orderByAsc(ProtectedFieldBulkTask::getId)
                .last("LIMIT " + bounded));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasActiveTask(String excludeTaskId) {
        LambdaQueryWrapper<ProtectedFieldBulkTask> wrapper = new LambdaQueryWrapper<ProtectedFieldBulkTask>()
                .isNotNull(ProtectedFieldBulkTask::getActiveScopeKey);
        if (excludeTaskId != null && !excludeTaskId.trim().isEmpty()) {
            wrapper.ne(ProtectedFieldBulkTask::getTaskId, excludeTaskId.trim());
        }
        return count(wrapper) > 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtectedFieldBulkTask findLatestTask(String tenantId) {
        return getOne(new LambdaQueryWrapper<ProtectedFieldBulkTask>()
                .eq(ProtectedFieldBulkTask::getScopeId, tenantId)
                .orderByDesc(ProtectedFieldBulkTask::getId)
                .last("LIMIT 1"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateSummary(String taskId, long totalCount, long successCount, long failureCount,
                                 long isolationCount, LocalDateTime finishedAt) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTask>()
                .eq(ProtectedFieldBulkTask::getTaskId, taskId)
                .set(ProtectedFieldBulkTask::getTotalCount, totalCount)
                .set(ProtectedFieldBulkTask::getSuccessCount, successCount)
                .set(ProtectedFieldBulkTask::getFailureCount, failureCount)
                .set(ProtectedFieldBulkTask::getIsolationCount, isolationCount)
                .set(ProtectedFieldBulkTask::getFinishedAt, finishedAt)
                .setSql("version = version + 1"));
        return affected == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean terminate(String taskId, String ownerInstance, String lockToken, String status,
                             LocalDateTime finishedAt) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTask>()
                .eq(ProtectedFieldBulkTask::getTaskId, taskId)
                .eq(ProtectedFieldBulkTask::getOwnerInstance, ownerInstance)
                .eq(ProtectedFieldBulkTask::getLockToken, lockToken)
                .set(ProtectedFieldBulkTask::getStatus, status)
                .set(ProtectedFieldBulkTask::getOwnerInstance, null)
                .set(ProtectedFieldBulkTask::getLockToken, null)
                .set(ProtectedFieldBulkTask::getLeaseUntil, finishedAt)
                .set(ProtectedFieldBulkTask::getFinishedAt, finishedAt)
                .set(ProtectedFieldBulkTask::getActiveScopeKey, null)
                .setSql("version = version + 1"));
        return affected == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean completeConfirmedTask(String taskId, LocalDateTime finishedAt) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTask>()
                .eq(ProtectedFieldBulkTask::getTaskId, taskId)
                .eq(ProtectedFieldBulkTask::getStatus, ProtectionBulkTaskStatus.SWITCHING.getCode())
                .set(ProtectedFieldBulkTask::getStatus, ProtectionBulkTaskStatus.COMPLETED.getCode())
                .set(ProtectedFieldBulkTask::getOwnerInstance, null)
                .set(ProtectedFieldBulkTask::getLockToken, null)
                .set(ProtectedFieldBulkTask::getLeaseUntil, finishedAt)
                .set(ProtectedFieldBulkTask::getFinishedAt, finishedAt)
                .set(ProtectedFieldBulkTask::getActiveScopeKey, null)
                .setSql("version = version + 1"));
        return affected == 1;
    }

    private List<String> claimableStatuses() {
        return Arrays.asList(ProtectionBulkTaskStatus.PENDING.getCode(),
                ProtectionBulkTaskStatus.PAUSED.getCode(),
                ProtectionBulkTaskStatus.RUNNING.getCode(),
                ProtectionBulkTaskStatus.VERIFYING.getCode());
    }
}
