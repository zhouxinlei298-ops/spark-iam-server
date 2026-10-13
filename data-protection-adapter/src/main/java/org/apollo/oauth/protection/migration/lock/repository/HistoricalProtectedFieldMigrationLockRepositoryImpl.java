package org.apollo.oauth.protection.migration.lock.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
import org.apollo.oauth.protection.migration.lock.entity.HistoricalProtectedFieldMigrationLock;
import org.apollo.oauth.protection.migration.lock.mapper.HistoricalProtectedFieldMigrationLockMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

/** 历史保护字段迁移数据库租约锁仓储实现。 */
@Repository
@InterceptorIgnore(tenantLine = "true")
public class HistoricalProtectedFieldMigrationLockRepositoryImpl
        implements HistoricalProtectedFieldMigrationLockRepository {

    private final HistoricalProtectedFieldMigrationLockMapper lockMapper;

    public HistoricalProtectedFieldMigrationLockRepositoryImpl(HistoricalProtectedFieldMigrationLockMapper lockMapper) {
        this.lockMapper = lockMapper;
    }

    @Override
    public boolean tryAcquire(String lockName, String lockOwner, long leaseMillis) {
        LocalDateTime lockedUntil = LocalDateTime.now().plusNanos(TimeUnit.MILLISECONDS.toNanos(leaseMillis));
        int renewed = lockMapper.update(null, new LambdaUpdateWrapper<HistoricalProtectedFieldMigrationLock>()
                .eq(HistoricalProtectedFieldMigrationLock::getLockName, lockName)
                .and(wrapper -> wrapper.eq(HistoricalProtectedFieldMigrationLock::getLockOwner, lockOwner)
                        .or().le(HistoricalProtectedFieldMigrationLock::getLockedUntil, LocalDateTime.now()))
                .set(HistoricalProtectedFieldMigrationLock::getLockOwner, lockOwner)
                .set(HistoricalProtectedFieldMigrationLock::getLockedUntil, lockedUntil));
        if (renewed == 1) {
            return true;
        }
        try {
            return lockMapper.insert(new HistoricalProtectedFieldMigrationLock()
                    .setLockName(lockName).setLockOwner(lockOwner).setLockedUntil(lockedUntil)) == 1;
        } catch (DuplicateKeyException ignored) {
            return false;
        }
    }

    @Override
    public void release(String lockName, String lockOwner) {
        lockMapper.update(null, new LambdaUpdateWrapper<HistoricalProtectedFieldMigrationLock>()
                .eq(HistoricalProtectedFieldMigrationLock::getLockName, lockName)
                .eq(HistoricalProtectedFieldMigrationLock::getLockOwner, lockOwner)
                .set(HistoricalProtectedFieldMigrationLock::getLockOwner, "")
                .set(HistoricalProtectedFieldMigrationLock::getLockedUntil, LocalDateTime.now()));
    }
}
