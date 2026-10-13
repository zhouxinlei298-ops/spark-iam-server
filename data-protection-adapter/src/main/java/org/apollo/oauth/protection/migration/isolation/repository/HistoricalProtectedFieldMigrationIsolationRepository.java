package org.apollo.oauth.protection.migration.isolation.repository;

import org.apollo.oauth.protection.migration.isolation.entity.HistoricalProtectedFieldMigrationIsolation;

/**
 * 历史受保护字段迁移隔离清单仓储。
 *
 * @author zhouxinlei
 * @since 2026-08-14
 */
public interface HistoricalProtectedFieldMigrationIsolationRepository {

    /**
     * 记录无法安全迁移的历史行。
     *
     * @param isolation 非敏感隔离元数据
     */
    void record(HistoricalProtectedFieldMigrationIsolation isolation);
}
