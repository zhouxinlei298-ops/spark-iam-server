package org.apollo.oauth.protection.migration.failure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.time.LocalDateTime;
import java.util.List;
import org.apollo.oauth.protection.migration.failure.repository.HistoricalProtectedFieldMigrationFailureRepository;
import org.apollo.oauth.protection.migration.failure.entity.HistoricalProtectedFieldMigrationFailure;
import org.apollo.oauth.protection.migration.failure.mapper.HistoricalProtectedFieldMigrationFailureMapper;
import org.springframework.stereotype.Repository;

/**
 * 字段级迁移失败清单的持久化实现。
 *
 * @author zhouxinlei
 * @since 2026-09-08
 */
@Repository
public class HistoricalProtectedFieldMigrationFailureRepositoryImpl extends ServiceImpl<HistoricalProtectedFieldMigrationFailureMapper, HistoricalProtectedFieldMigrationFailure>
        implements HistoricalProtectedFieldMigrationFailureRepository {

    private static final String PENDING = "PENDING";
    private static final String RESOLVED = "RESOLVED";
    private static final String EXECUTION_FAILED = "MIGRATION_FIELD_EXECUTION_FAILED";

    /**
     * {@inheritDoc}
     */
    @Override
    public void recordFailure(String ownerType, String fieldCode) {
        LocalDateTime now = LocalDateTime.now();
        HistoricalProtectedFieldMigrationFailure existing = getOne(
                new LambdaQueryWrapper<HistoricalProtectedFieldMigrationFailure>()
                        .eq(HistoricalProtectedFieldMigrationFailure::getOwnerType, ownerType)
                        .eq(HistoricalProtectedFieldMigrationFailure::getFieldCode, fieldCode));
        if (existing != null) {
            if (!update(new LambdaUpdateWrapper<HistoricalProtectedFieldMigrationFailure>()
                    .eq(HistoricalProtectedFieldMigrationFailure::getId, existing.getId())
                    .set(HistoricalProtectedFieldMigrationFailure::getReasonCode, EXECUTION_FAILED)
                    .set(HistoricalProtectedFieldMigrationFailure::getStatus, PENDING)
                    .set(HistoricalProtectedFieldMigrationFailure::getLastFailedAt, now))) {
                throw new IllegalStateException("historical migration field failure update was rejected");
            }
            return;
        }
        if (!save(new HistoricalProtectedFieldMigrationFailure().setOwnerType(ownerType).setFieldCode(fieldCode)
                .setReasonCode(EXECUTION_FAILED).setStatus(PENDING).setLastFailedAt(now))) {
            throw new IllegalStateException("historical migration field failure was rejected");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void resolve(String ownerType, String fieldCode) {
        update(new LambdaUpdateWrapper<HistoricalProtectedFieldMigrationFailure>()
                .eq(HistoricalProtectedFieldMigrationFailure::getOwnerType, ownerType)
                .eq(HistoricalProtectedFieldMigrationFailure::getFieldCode, fieldCode)
                .eq(HistoricalProtectedFieldMigrationFailure::getStatus, PENDING)
                .set(HistoricalProtectedFieldMigrationFailure::getStatus, RESOLVED));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<HistoricalProtectedFieldMigrationFailure> listPending() {
        return list(new LambdaQueryWrapper<HistoricalProtectedFieldMigrationFailure>()
                .eq(HistoricalProtectedFieldMigrationFailure::getStatus, PENDING)
                .orderByAsc(HistoricalProtectedFieldMigrationFailure::getLastFailedAt)
                .orderByAsc(HistoricalProtectedFieldMigrationFailure::getId));
    }
}
