package com.github.sparkzxl.oauth.protection.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.UUID;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkOperationType;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkTaskStatus;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTask;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTaskField;
import com.github.sparkzxl.oauth.protection.infrastructure.mapper.ProtectedFieldBulkTaskFieldMapper;
import com.github.sparkzxl.oauth.protection.infrastructure.mapper.ProtectedFieldBulkTaskMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 批量任务仓储租约与游标语义测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class ProtectedFieldBulkTaskRepositoryImplTest {

    private JdbcTemplate jdbcTemplate;
    private ProtectedFieldBulkTaskRepositoryImpl taskRepository;
    private ProtectedFieldBulkTaskFieldRepositoryImpl fieldRepository;

    @BeforeEach
    void setUp() throws Exception {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sys_protected_field_bulk_task ("
                    + "id BIGINT PRIMARY KEY, task_id VARCHAR(64) NOT NULL, operation_type VARCHAR(16) NOT NULL, "
                    + "scope_type VARCHAR(16) NOT NULL, scope_id VARCHAR(64) NOT NULL, "
                    + "active_scope_key VARCHAR(128), status VARCHAR(32) NOT NULL, owner_instance VARCHAR(128), "
                    + "lock_token VARCHAR(64), lease_until TIMESTAMP, operator_id VARCHAR(64), reason_code VARCHAR(64), "
                    + "total_count BIGINT DEFAULT 0, success_count BIGINT DEFAULT 0, failure_count BIGINT DEFAULT 0, "
                    + "isolation_count BIGINT DEFAULT 0, started_at TIMESTAMP, finished_at TIMESTAMP, "
                    + "version INT DEFAULT 0, created_at TIMESTAMP, updated_at TIMESTAMP, "
                    + "CONSTRAINT uk_task_id UNIQUE (task_id), CONSTRAINT uk_active_scope UNIQUE (active_scope_key))");
            statement.execute("CREATE TABLE sys_protected_field_bulk_task_field ("
                    + "id BIGINT PRIMARY KEY, task_id VARCHAR(64) NOT NULL, owner_type VARCHAR(32) NOT NULL, "
                    + "field_code VARCHAR(64) NOT NULL, data_state VARCHAR(16), total_count BIGINT DEFAULT 0, "
                    + "processed_count BIGINT DEFAULT 0, success_count BIGINT DEFAULT 0, failure_count BIGINT DEFAULT 0, "
                    + "isolation_count BIGINT DEFAULT 0, failure_reason_code VARCHAR(64), "
                    + "cursor_record_id BIGINT DEFAULT 0, batch_token VARCHAR(128), "
                    + "completed TINYINT DEFAULT 0, version INT DEFAULT 0, created_at TIMESTAMP, updated_at TIMESTAMP, "
                    + "CONSTRAINT uk_task_field UNIQUE (task_id, owner_type, field_code))");
        }

        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), ProtectedFieldBulkTask.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""),
                ProtectedFieldBulkTaskField.class);
        configuration.addMapper(ProtectedFieldBulkTaskMapper.class);
        configuration.addMapper(ProtectedFieldBulkTaskFieldMapper.class);
        MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setConfiguration(configuration);
        SqlSessionTemplate template = new SqlSessionTemplate(factoryBean.getObject());
        taskRepository = new ProtectedFieldBulkTaskRepositoryImpl();
        ReflectionTestUtils.setField(taskRepository, "baseMapper",
                template.getMapper(ProtectedFieldBulkTaskMapper.class));
        fieldRepository = new ProtectedFieldBulkTaskFieldRepositoryImpl();
        ReflectionTestUtils.setField(fieldRepository, "baseMapper",
                template.getMapper(ProtectedFieldBulkTaskFieldMapper.class));
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    void leaseClaimRenewReleaseAndActiveScopeMutexFollowDatabaseCas() {
        assertThat(taskRepository.createIfAbsent(task("t1", "tenant-a"))).isTrue();
        assertThat(taskRepository.createIfAbsent(task("t2", "tenant-a"))).isFalse();

        assertThat(taskRepository.claim("t1", "owner-a", "token-a", LocalDateTime.now().plusMinutes(5))).isTrue();
        assertThat(taskRepository.findByTaskId("t1").getStatus())
                .isEqualTo(ProtectionBulkTaskStatus.RUNNING.getCode());
        assertThat(taskRepository.renewLease("t1", "owner-x", "token-a", LocalDateTime.now().plusMinutes(10)))
                .isFalse();
        assertThat(taskRepository.renewLease("t1", "owner-a", "token-a", LocalDateTime.now().plusMinutes(10)))
                .isTrue();
        assertThat(taskRepository.claim("t1", "owner-b", "token-b", LocalDateTime.now().plusMinutes(5))).isFalse();

        jdbcTemplate.update("UPDATE sys_protected_field_bulk_task SET lease_until = ? WHERE task_id = ?",
                LocalDateTime.now().minusMinutes(1), "t1");
        assertThat(taskRepository.claim("t1", "owner-b", "token-b", LocalDateTime.now().plusMinutes(5))).isTrue();
        assertThat(taskRepository.releaseLease("t1", "owner-b", "token-b",
                ProtectionBulkTaskStatus.PAUSED.getCode())).isTrue();
        ProtectedFieldBulkTask released = taskRepository.findByTaskId("t1");
        assertThat(released.getStatus()).isEqualTo(ProtectionBulkTaskStatus.PAUSED.getCode());
        assertThat(released.getOwnerInstance()).isNull();
        assertThat(released.getLockToken()).isNull();
    }

    @Test
    void cancelReleasesActiveScopeMutexAndLease() {
        assertThat(taskRepository.createIfAbsent(task("t1", "tenant-a"))).isTrue();
        assertThat(taskRepository.claim("t1", "owner-a", "token-a", LocalDateTime.now().plusMinutes(5))).isTrue();

        assertThat(taskRepository.cancel("t1", ProtectionBulkTaskStatus.RUNNING.getCode(),
                LocalDateTime.now())).isTrue();
        assertThat(taskRepository.cancel("t1", ProtectionBulkTaskStatus.RUNNING.getCode(),
                LocalDateTime.now())).isFalse();

        ProtectedFieldBulkTask cancelled = taskRepository.findByTaskId("t1");
        assertThat(cancelled.getStatus()).isEqualTo(ProtectionBulkTaskStatus.CANCELLED.getCode());
        assertThat(cancelled.getActiveScopeKey()).isNull();
        assertThat(cancelled.getOwnerInstance()).isNull();
        assertThat(cancelled.getLockToken()).isNull();
        assertThat(cancelled.getFinishedAt()).isNotNull();
        assertThat(taskRepository.createIfAbsent(task("t2", "tenant-a"))).isTrue();
    }

    @Test
    void fieldCursorUsesOptimisticVersion() {
        ProtectedFieldBulkTaskField field = new ProtectedFieldBulkTaskField()
                .setTaskId("t1").setOwnerType("USER").setFieldCode("PHONE")
                .setDataState("PROTECTED").setCursorRecordId(0L).setCompleted(Boolean.FALSE).setVersion(0);
        assertThat(fieldRepository.insertIfAbsent(field)).isTrue();
        assertThat(fieldRepository.insertIfAbsent(field)).isFalse();

        assertThat(fieldRepository.advanceCursor("t1", "USER", "PHONE", 0, 100L, "batch-1", false)).isTrue();
        ProtectedFieldBulkTaskField advanced = fieldRepository.listByTaskId("t1").get(0);
        assertThat(advanced.getCursorRecordId()).isEqualTo(100L);
        assertThat(advanced.getBatchToken()).isEqualTo("batch-1");
        assertThat(advanced.getVersion()).isEqualTo(1);
        assertThat(fieldRepository.advanceCursor("t1", "USER", "PHONE", 0, 200L, "stale", false)).isFalse();
        assertThat(fieldRepository.advanceCursor("t1", "USER", "PHONE", 1, 200L, "batch-2", true)).isTrue();
    }

    private ProtectedFieldBulkTask task(String taskId, String scopeId) {
        return new ProtectedFieldBulkTask().setTaskId(taskId)
                .setOperationType(ProtectionBulkOperationType.ENCRYPT.getCode())
                .setScopeType("TENANT").setScopeId(scopeId).setActiveScopeKey(scopeId)
                .setStatus(ProtectionBulkTaskStatus.PENDING.getCode())
                .setTotalCount(0L).setSuccessCount(0L).setFailureCount(0L).setIsolationCount(0L)
                .setVersion(0);
    }
}
