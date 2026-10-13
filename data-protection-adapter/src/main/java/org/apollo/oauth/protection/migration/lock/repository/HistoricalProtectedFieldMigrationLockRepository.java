package org.apollo.oauth.protection.migration.lock.repository;

/**
 * 历史受保护字段迁移分布式锁仓储。
 *
 * @author zhouxinlei
 * @since 2026-08-14
 */
public interface HistoricalProtectedFieldMigrationLockRepository {

    /**
     * 尝试获取或续期迁移锁。
     *
     * @param lockName    锁名称
     * @param lockOwner   当前调度实例标识
     * @param leaseMillis 租约时长
     * @return 是否获取成功
     */
    boolean tryAcquire(String lockName, String lockOwner, long leaseMillis);

    /**
     * 释放当前实例持有的迁移锁。
     *
     * @param lockName  锁名称
     * @param lockOwner 当前调度实例标识
     */
    void release(String lockName, String lockOwner);
}
