package org.apollo.oauth.protection.migration.checkpoint.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.protection.migration.checkpoint.entity.HistoricalProtectedFieldMigrationTaskCheckpoint;
import org.apollo.oauth.protection.migration.checkpoint.mapper.HistoricalProtectedFieldMigrationTaskCheckpointMapper;
import org.springframework.stereotype.Repository;

/** 历史受保护字段迁移任务断点仓储实现。 */
@Repository
@InterceptorIgnore(tenantLine = "true")
public class HistoricalProtectedFieldMigrationTaskCheckpointRepositoryImpl
        extends ServiceImpl<HistoricalProtectedFieldMigrationTaskCheckpointMapper,
        HistoricalProtectedFieldMigrationTaskCheckpoint>
        implements HistoricalProtectedFieldMigrationTaskCheckpointRepository {

    @Override
    public HistoricalProtectedFieldMigrationTaskCheckpoint get(String taskId, String ownerType, String fieldCode) {
        return getOne(new LambdaQueryWrapper<HistoricalProtectedFieldMigrationTaskCheckpoint>()
                .eq(HistoricalProtectedFieldMigrationTaskCheckpoint::getTaskId, taskId)
                .eq(HistoricalProtectedFieldMigrationTaskCheckpoint::getOwnerType, ownerType)
                .eq(HistoricalProtectedFieldMigrationTaskCheckpoint::getFieldCode, fieldCode));
    }

    @Override
    public void advance(String taskId, String ownerType, String fieldCode, Long lastRecordId,
                        String lastBatchToken, boolean completed) {
        if (taskId == null || taskId.trim().isEmpty() || lastRecordId == null || lastRecordId < 0L) {
            throw new IllegalArgumentException("historical migration task checkpoint identity is required");
        }
        HistoricalProtectedFieldMigrationTaskCheckpoint existing = get(taskId, ownerType, fieldCode);
        if (existing == null) {
            if (!save(new HistoricalProtectedFieldMigrationTaskCheckpoint().setTaskId(taskId).setOwnerType(ownerType)
                    .setFieldCode(fieldCode).setLastRecordId(lastRecordId).setLastBatchToken(lastBatchToken)
                    .setCompleted(completed).setVersion(0))) {
                throw new IllegalStateException("historical migration task checkpoint was rejected");
            }
            return;
        }
        if (lastRecordId < existing.getLastRecordId()) {
            throw new IllegalStateException("historical migration checkpoint must be monotonic");
        }
        boolean updated = update(new LambdaUpdateWrapper<HistoricalProtectedFieldMigrationTaskCheckpoint>()
                .eq(HistoricalProtectedFieldMigrationTaskCheckpoint::getId, existing.getId())
                .eq(HistoricalProtectedFieldMigrationTaskCheckpoint::getVersion, existing.getVersion())
                .set(HistoricalProtectedFieldMigrationTaskCheckpoint::getLastRecordId, lastRecordId)
                .set(HistoricalProtectedFieldMigrationTaskCheckpoint::getLastBatchToken, lastBatchToken)
                .set(HistoricalProtectedFieldMigrationTaskCheckpoint::getCompleted, completed)
                .set(HistoricalProtectedFieldMigrationTaskCheckpoint::getVersion, existing.getVersion() + 1));
        if (!updated) {
            throw new IllegalStateException("historical migration task checkpoint was concurrently changed");
        }
    }
}
