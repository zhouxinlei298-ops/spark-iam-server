package org.apollo.oauth.protection.migration.isolation.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.protection.migration.isolation.repository.HistoricalProtectedFieldMigrationIsolationRepository;
import org.apollo.oauth.protection.migration.isolation.entity.HistoricalProtectedFieldMigrationIsolation;
import org.apollo.oauth.protection.migration.isolation.mapper.HistoricalProtectedFieldMigrationIsolationMapper;
import org.springframework.stereotype.Repository;

/**
 * 历史保护字段迁移Isolation仓储实现。
 *
 * @author zhouxinlei
 * @since 2026-08-14
 */
@Repository
@InterceptorIgnore(tenantLine = "true")
public class HistoricalProtectedFieldMigrationIsolationRepositoryImpl
        extends ServiceImpl<HistoricalProtectedFieldMigrationIsolationMapper, HistoricalProtectedFieldMigrationIsolation>
        implements HistoricalProtectedFieldMigrationIsolationRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public void record(HistoricalProtectedFieldMigrationIsolation isolation) {
        HistoricalProtectedFieldMigrationIsolation existing = getOne(new LambdaQueryWrapper<HistoricalProtectedFieldMigrationIsolation>()
                .eq(HistoricalProtectedFieldMigrationIsolation::getOwnerType, isolation.getOwnerType())
                .eq(HistoricalProtectedFieldMigrationIsolation::getFieldCode, isolation.getFieldCode())
                .eq(HistoricalProtectedFieldMigrationIsolation::getRecordId, isolation.getRecordId()));
        if (existing != null) {
            return;
        }
        if (!save(isolation)) {
            throw new IllegalStateException("historical migration isolation was rejected");
        }
    }
}
