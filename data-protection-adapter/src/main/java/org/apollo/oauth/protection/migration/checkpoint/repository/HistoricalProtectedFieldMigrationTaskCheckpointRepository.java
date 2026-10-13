package org.apollo.oauth.protection.migration.checkpoint.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import org.apollo.oauth.protection.migration.checkpoint.entity.HistoricalProtectedFieldMigrationTaskCheckpoint;

/** 历史受保护字段迁移任务断点仓储。 */
public interface HistoricalProtectedFieldMigrationTaskCheckpointRepository
        extends IService<HistoricalProtectedFieldMigrationTaskCheckpoint> {

    HistoricalProtectedFieldMigrationTaskCheckpoint get(String taskId, String ownerType, String fieldCode);

    void advance(String taskId, String ownerType, String fieldCode, Long lastRecordId, String lastBatchToken,
                 boolean completed);
}
