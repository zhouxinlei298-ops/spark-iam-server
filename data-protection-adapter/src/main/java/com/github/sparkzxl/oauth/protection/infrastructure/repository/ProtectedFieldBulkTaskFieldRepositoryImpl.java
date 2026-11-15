package com.github.sparkzxl.oauth.protection.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldBulkTaskFieldRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTaskField;
import com.github.sparkzxl.oauth.protection.infrastructure.mapper.ProtectedFieldBulkTaskFieldMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

/**
 * 受保护字段批量任务字段进度仓储实现。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
@Repository
public class ProtectedFieldBulkTaskFieldRepositoryImpl
        extends ServiceImpl<ProtectedFieldBulkTaskFieldMapper, ProtectedFieldBulkTaskField>
        implements ProtectedFieldBulkTaskFieldRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ProtectedFieldBulkTaskField> listByTaskId(String taskId) {
        return list(new LambdaQueryWrapper<ProtectedFieldBulkTaskField>()
                .eq(ProtectedFieldBulkTaskField::getTaskId, taskId)
                .orderByAsc(ProtectedFieldBulkTaskField::getId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean insertIfAbsent(ProtectedFieldBulkTaskField field) {
        try {
            return save(field);
        } catch (DuplicateKeyException ignored) {
            return false;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean advanceCursor(String taskId, String ownerType, String fieldCode, int expectedVersion,
                                 long cursorRecordId, String batchToken, boolean completed) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTaskField>()
                .eq(ProtectedFieldBulkTaskField::getTaskId, taskId)
                .eq(ProtectedFieldBulkTaskField::getOwnerType, ownerType)
                .eq(ProtectedFieldBulkTaskField::getFieldCode, fieldCode)
                .eq(ProtectedFieldBulkTaskField::getVersion, expectedVersion)
                .set(ProtectedFieldBulkTaskField::getCursorRecordId, cursorRecordId)
                .set(ProtectedFieldBulkTaskField::getBatchToken, batchToken)
                .set(ProtectedFieldBulkTaskField::getCompleted, completed)
                .set(ProtectedFieldBulkTaskField::getVersion, expectedVersion + 1));
        return affected == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateProgress(String taskId, String ownerType, String fieldCode, int expectedVersion,
                                  long cursorRecordId, String batchToken, boolean completed, String dataState,
                                  long processedCount, long successCount, long failureCount, long isolationCount) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTaskField>()
                .eq(ProtectedFieldBulkTaskField::getTaskId, taskId)
                .eq(ProtectedFieldBulkTaskField::getOwnerType, ownerType)
                .eq(ProtectedFieldBulkTaskField::getFieldCode, fieldCode)
                .eq(ProtectedFieldBulkTaskField::getVersion, expectedVersion)
                .set(ProtectedFieldBulkTaskField::getCursorRecordId, cursorRecordId)
                .set(ProtectedFieldBulkTaskField::getBatchToken, batchToken)
                .set(ProtectedFieldBulkTaskField::getCompleted, completed)
                .set(ProtectedFieldBulkTaskField::getDataState, dataState)
                .set(ProtectedFieldBulkTaskField::getProcessedCount, processedCount)
                .set(ProtectedFieldBulkTaskField::getSuccessCount, successCount)
                .set(ProtectedFieldBulkTaskField::getFailureCount, failureCount)
                .set(ProtectedFieldBulkTaskField::getIsolationCount, isolationCount)
                .set(ProtectedFieldBulkTaskField::getFailureReasonCode, null)
                .set(ProtectedFieldBulkTaskField::getVersion, expectedVersion + 1));
        return affected == 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean markVerificationFailure(String taskId, String ownerType, String fieldCode,
                                           int expectedVersion, String reasonCode) {
        int affected = baseMapper.update(null, new LambdaUpdateWrapper<ProtectedFieldBulkTaskField>()
                .eq(ProtectedFieldBulkTaskField::getTaskId, taskId)
                .eq(ProtectedFieldBulkTaskField::getOwnerType, ownerType)
                .eq(ProtectedFieldBulkTaskField::getFieldCode, fieldCode)
                .eq(ProtectedFieldBulkTaskField::getVersion, expectedVersion)
                .set(ProtectedFieldBulkTaskField::getDataState,
                        com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState.INVALID.name())
                .set(ProtectedFieldBulkTaskField::getCompleted, Boolean.TRUE)
                .set(ProtectedFieldBulkTaskField::getFailureReasonCode, reasonCode)
                .set(ProtectedFieldBulkTaskField::getVersion, expectedVersion + 1));
        return affected == 1;
    }
}
