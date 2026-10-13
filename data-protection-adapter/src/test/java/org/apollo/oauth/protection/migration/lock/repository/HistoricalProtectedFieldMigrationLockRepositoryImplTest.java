package org.apollo.oauth.protection.migration.lock.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apollo.oauth.protection.migration.lock.entity.HistoricalProtectedFieldMigrationLock;
import org.apollo.oauth.protection.migration.lock.mapper.HistoricalProtectedFieldMigrationLockMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

/**
 * 数据库租约锁竞争语义测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@ExtendWith(MockitoExtension.class)
class HistoricalProtectedFieldMigrationLockRepositoryImplTest {

    @Mock
    private HistoricalProtectedFieldMigrationLockMapper lockMapper;

    @BeforeEach
    void initTableMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                HistoricalProtectedFieldMigrationLock.class);
    }

    @Test
    void acquireSucceedsThroughConditionalUpdateWithoutInsert() {
        HistoricalProtectedFieldMigrationLockRepositoryImpl repository =
                new HistoricalProtectedFieldMigrationLockRepositoryImpl(lockMapper);
        when(lockMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        assertThat(repository.tryAcquire("task-lock", "owner-a", 30_000L)).isTrue();

        verify(lockMapper).update(isNull(), any(LambdaUpdateWrapper.class));
        verify(lockMapper, never()).insert(any(HistoricalProtectedFieldMigrationLock.class));
    }

    @Test
    void acquireFailsImmediatelyWhenInsertCollides() {
        HistoricalProtectedFieldMigrationLockRepositoryImpl repository =
                new HistoricalProtectedFieldMigrationLockRepositoryImpl(lockMapper);
        when(lockMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(0);
        when(lockMapper.insert(any(HistoricalProtectedFieldMigrationLock.class)))
                .thenThrow(new DuplicateKeyException("lock already claimed"));

        assertThat(repository.tryAcquire("task-lock", "owner-a", 30_000L)).isFalse();
    }

    @Test
    void releaseUsesOwnerScopedConditionalUpdate() {
        HistoricalProtectedFieldMigrationLockRepositoryImpl repository =
                new HistoricalProtectedFieldMigrationLockRepositoryImpl(lockMapper);
        when(lockMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        repository.release("task-lock", "owner-a");

        verify(lockMapper).update(isNull(), any(LambdaUpdateWrapper.class));
        verify(lockMapper, never()).insert(any(HistoricalProtectedFieldMigrationLock.class));
    }
}
