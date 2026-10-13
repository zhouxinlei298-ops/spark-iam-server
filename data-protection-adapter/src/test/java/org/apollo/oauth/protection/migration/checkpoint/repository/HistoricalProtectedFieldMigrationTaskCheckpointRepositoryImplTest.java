package org.apollo.oauth.protection.migration.checkpoint.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.assertj.core.groups.Tuple;
import org.mockito.ArgumentCaptor;
import org.apollo.oauth.protection.migration.checkpoint.entity.HistoricalProtectedFieldMigrationTaskCheckpoint;
import org.apollo.oauth.protection.migration.checkpoint.mapper.HistoricalProtectedFieldMigrationTaskCheckpointMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 任务化历史迁移断点测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class HistoricalProtectedFieldMigrationTaskCheckpointRepositoryImplTest {

    private HistoricalProtectedFieldMigrationTaskCheckpointMapper checkpointMapper;
    private HistoricalProtectedFieldMigrationTaskCheckpointRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                HistoricalProtectedFieldMigrationTaskCheckpoint.class);
        checkpointMapper = mock(HistoricalProtectedFieldMigrationTaskCheckpointMapper.class);
        repository = new HistoricalProtectedFieldMigrationTaskCheckpointRepositoryImpl();
        ReflectionTestUtils.setField(repository, "baseMapper", checkpointMapper);
    }

    @Test
    void insertUsesTaskOwnerAndFieldScopedIdentity() {
        when(checkpointMapper.selectOne(any(Wrapper.class))).thenReturn(null);
        when(checkpointMapper.insert(any(HistoricalProtectedFieldMigrationTaskCheckpoint.class))).thenReturn(1);

        repository.advance("task-a", "user", "contact_phone", 10L, "batch-a", false);
        repository.advance("task-b", "user", "contact_phone", 11L, "batch-b", true);

        ArgumentCaptor<HistoricalProtectedFieldMigrationTaskCheckpoint> checkpoints =
                ArgumentCaptor.forClass(HistoricalProtectedFieldMigrationTaskCheckpoint.class);
        verify(checkpointMapper, never()).update(any(), any(Wrapper.class));
        verify(checkpointMapper, Mockito.times(2)).insert(checkpoints.capture());
        assertThat(checkpoints.getAllValues()).extracting(
                        HistoricalProtectedFieldMigrationTaskCheckpoint::getTaskId,
                        HistoricalProtectedFieldMigrationTaskCheckpoint::getOwnerType,
                        HistoricalProtectedFieldMigrationTaskCheckpoint::getFieldCode,
                        HistoricalProtectedFieldMigrationTaskCheckpoint::getLastRecordId,
                        HistoricalProtectedFieldMigrationTaskCheckpoint::getLastBatchToken,
                        HistoricalProtectedFieldMigrationTaskCheckpoint::getCompleted,
                        HistoricalProtectedFieldMigrationTaskCheckpoint::getVersion)
                .containsExactly(
                        Tuple.tuple("task-a", "user", "contact_phone", 10L, "batch-a", false, 0),
                        Tuple.tuple("task-b", "user", "contact_phone", 11L, "batch-b", true, 0));
    }

    @Test
    void advanceOnlyAcceptsMonotonicRecordId() {
        HistoricalProtectedFieldMigrationTaskCheckpoint existing = checkpoint(
                "task-a", "user", "contact_phone", 5L, 1);
        when(checkpointMapper.selectOne(any(Wrapper.class))).thenReturn(existing);
        when(checkpointMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        repository.advance("task-a", "user", "contact_phone", 5L, "same-id", false);
        repository.advance("task-a", "user", "contact_phone", 6L, "batch-a", false);

        verify(checkpointMapper, Mockito.times(2)).update(isNull(), any(LambdaUpdateWrapper.class));
        assertThatThrownBy(() -> repository.advance(
                "task-a", "user", "contact_phone", 4L, "regressed", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("historical migration checkpoint must be monotonic");
        verify(checkpointMapper, Mockito.times(2)).update(isNull(), any(LambdaUpdateWrapper.class));
    }

    @Test
    void advanceRejectsConcurrentVersionChange() {
        HistoricalProtectedFieldMigrationTaskCheckpoint existing = checkpoint(
                "task-a", "user", "contact_phone", 5L, 2);
        when(checkpointMapper.selectOne(any(Wrapper.class))).thenReturn(existing);
        when(checkpointMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(0);

        assertThatThrownBy(() -> repository.advance(
                "task-a", "user", "contact_phone", 6L, "batch-a", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("historical migration task checkpoint was concurrently changed");
    }

    @Test
    void advanceRequiresTaskAndNonNegativeRecordId() {
        assertThatThrownBy(() -> repository.advance(
                " ", "user", "contact_phone", 1L, null, false))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.advance(
                "task-a", "user", "contact_phone", -1L, null, false))
                .isInstanceOf(IllegalArgumentException.class);
        verify(checkpointMapper, never()).insert(any(HistoricalProtectedFieldMigrationTaskCheckpoint.class));
        verify(checkpointMapper, never()).update(any(), any(Wrapper.class));
    }

    private HistoricalProtectedFieldMigrationTaskCheckpoint checkpoint(
            String taskId, String ownerType, String fieldCode, Long lastRecordId, int version) {
        return new HistoricalProtectedFieldMigrationTaskCheckpoint().setId(1L).setTaskId(taskId)
                .setOwnerType(ownerType).setFieldCode(fieldCode).setLastRecordId(lastRecordId)
                .setLastBatchToken("previous").setCompleted(false).setVersion(version);
    }
}
