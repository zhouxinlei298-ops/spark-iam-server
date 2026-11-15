package com.github.sparkzxl.oauth.protection.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBulkBatchOutcome;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBulkTaskLease;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionBulkBusinessGateway;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityCatalog;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityDescriptor;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkOperationType;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkTaskStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldValueRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTask;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTaskField;
import com.github.sparkzxl.oauth.protection.infrastructure.mapper.ProtectedFieldBulkTaskFieldMapper;
import com.github.sparkzxl.oauth.protection.infrastructure.mapper.ProtectedFieldBulkTaskMapper;
import com.github.sparkzxl.oauth.protection.infrastructure.repository.ProtectedFieldBulkTaskFieldRepositoryImpl;
import com.github.sparkzxl.oauth.protection.infrastructure.repository.ProtectedFieldBulkTaskRepositoryImpl;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 批量治理任务调度执行器语义测试。
 *
 * <p>覆盖数据库租约认领、批次边界暂停与取消、租约丢失停止、批次失败隔离以及完成后的待切换状态。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
class ProtectionBulkTaskExecutionServiceTest {

    private static final String INSTANCE = "instance-a";

    private JdbcTemplate jdbcTemplate;
    private ProtectedFieldBulkTaskRepositoryImpl taskRepository;
    private ProtectedFieldBulkTaskFieldRepositoryImpl fieldRepository;
    private FakeGateway gateway;
    private ProtectionBulkFieldConverter converter;
    private ProtectionBulkTaskExecutionService executionService;

    @SuppressWarnings("unchecked")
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

        gateway = new FakeGateway();
        converter = mock(ProtectionBulkFieldConverter.class);
        com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldValueRepository projectionRepository =
                mock(com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldValueRepository.class);
        when(projectionRepository.countByScope("tenant-a", "USER", "PHONE")).thenReturn(2L);
        when(projectionRepository.countCompleteByScope("tenant-a", "USER", "PHONE")).thenReturn(2L);
        ObjectProvider<PlatformTransactionManager> transactionManagerProvider = mock(ObjectProvider.class);
        when(transactionManagerProvider.getIfAvailable()).thenReturn(null);
        DataProtectionAdapterProperties properties = new DataProtectionAdapterProperties();
        properties.getBulkTask().setBatchSize(2);
        properties.getBulkTask().setMaxBatchesPerRun(5);
        executionService = new ProtectionBulkTaskExecutionService(taskRepository, fieldRepository, catalog(),
                gateway, converter, properties, transactionManagerProvider,
                new ProtectionDataStateScanner(
                        projectionRepository, gateway));
    }

    @Test
    void completesTaskAndPublishesReadyToSwitchAfterAllFieldsDone() {
        seedTask(ProtectionBulkOperationType.ENCRYPT);
        gateway.batches.add(Arrays.asList(1L, 2L));
        when(converter.convertBatch(anyString(), any(), any(), anyList(), any()))
                .thenReturn(new ProtectionBulkBatchOutcome(2, 2, 0, 0, 2L, null));

        ProtectionBulkTaskLease lease = executionService.claimNext(INSTANCE);
        assertThat(lease).isNotNull();
        assertThat(executionService.executeClaimed(lease)).isEqualTo(ProtectionBulkTaskStatus.VERIFYING);

        jdbcTemplate.update("UPDATE sys_protected_field_bulk_task SET lease_until = ? WHERE task_id = ?",
                LocalDateTime.now().minusSeconds(1), "t1");
        ProtectionBulkTaskLease verificationLease = executionService.claimNext(INSTANCE);
        assertThat(verificationLease).isNotNull();
        assertThat(executionService.executeClaimed(verificationLease))
                .isEqualTo(ProtectionBulkTaskStatus.READY_TO_SWITCH);

        ProtectedFieldBulkTask task = taskRepository.findByTaskId("t1");
        assertThat(task.getStatus()).isEqualTo(ProtectionBulkTaskStatus.READY_TO_SWITCH.getCode());
        assertThat(task.getActiveScopeKey()).isEqualTo("ACTIVE");
        assertThat(task.getOwnerInstance()).isNull();
        assertThat(task.getTotalCount()).isEqualTo(2L);
        assertThat(task.getSuccessCount()).isEqualTo(2L);
        ProtectedFieldBulkTaskField field = fieldRepository.listByTaskId("t1").get(0);
        assertThat(field.getCompleted()).isTrue();
        assertThat(field.getDataState()).isEqualTo(ProtectionDataState.PROTECTED.name());
        assertThat(field.getCursorRecordId()).isEqualTo(2L);
        assertThat(field.getProcessedCount()).isEqualTo(2L);
        verify(converter).convertBatch(anyString(), any(), any(), anyList(), any());
    }

    @Test
    void stopsAtBatchBoundaryWhenTaskIsPaused() {
        seedTask(ProtectionBulkOperationType.ENCRYPT);
        gateway.batches.add(Arrays.asList(1L, 2L));
        ProtectionBulkTaskLease lease = executionService.claimNext(INSTANCE);
        assertThat(taskRepository.updateStatus("t1", ProtectionBulkTaskStatus.RUNNING.getCode(),
                ProtectionBulkTaskStatus.PAUSED.getCode())).isTrue();

        assertThat(executionService.executeClaimed(lease)).isEqualTo(ProtectionBulkTaskStatus.PAUSED);

        ProtectedFieldBulkTask task = taskRepository.findByTaskId("t1");
        assertThat(task.getStatus()).isEqualTo(ProtectionBulkTaskStatus.PAUSED.getCode());
        assertThat(task.getActiveScopeKey()).isEqualTo("ACTIVE");
        assertThat(task.getOwnerInstance()).isNull();
        verify(converter, never()).convertBatch(anyString(), any(), any(), anyList(), any());
        assertThat(fieldRepository.listByTaskId("t1").get(0).getCursorRecordId()).isZero();
    }

    @Test
    void failsTaskWhenVerificationFindsTargetStateMismatch() {
        seedTask(ProtectionBulkOperationType.DECRYPT);
        gateway.batches.add(Arrays.asList(1L, 2L));
        when(converter.convertBatch(anyString(), any(), any(), anyList(), any()))
                .thenReturn(new ProtectionBulkBatchOutcome(2, 2, 0, 0, 2L, null));

        ProtectionBulkTaskLease lease = executionService.claimNext(INSTANCE);
        assertThat(executionService.executeClaimed(lease)).isEqualTo(ProtectionBulkTaskStatus.VERIFYING);

        jdbcTemplate.update("UPDATE sys_protected_field_bulk_task SET lease_until = ? WHERE task_id = ?",
                LocalDateTime.now().minusSeconds(1), "t1");
        ProtectionBulkTaskLease verificationLease = executionService.claimNext(INSTANCE);
        assertThat(executionService.executeClaimed(verificationLease)).isEqualTo(ProtectionBulkTaskStatus.FAILED);

        ProtectedFieldBulkTask task = taskRepository.findByTaskId("t1");
        assertThat(task.getStatus()).isEqualTo(ProtectionBulkTaskStatus.FAILED.getCode());
        assertThat(task.getActiveScopeKey()).isNull();
        ProtectedFieldBulkTaskField field = fieldRepository.listByTaskId("t1").get(0);
        assertThat(field.getDataState()).isEqualTo(ProtectionDataState.INVALID.name());
        assertThat(field.getFailureReasonCode()).isEqualTo("PROTECTION_VERIFICATION_FAILED");
    }

    @Test
    void reclaimsExpiredVerifyingTaskAndPublishesReadyToSwitch() {
        seedTask(ProtectionBulkOperationType.ENCRYPT);
        jdbcTemplate.update("UPDATE sys_protected_field_bulk_task_field SET completed = TRUE, "
                + "data_state = ?, processed_count = 2, success_count = 2 WHERE task_id = ?",
                ProtectionDataState.PROTECTED.name(), "t1");
        jdbcTemplate.update("UPDATE sys_protected_field_bulk_task SET status = ?, lease_until = ?, "
                        + "owner_instance = ?, lock_token = ? WHERE task_id = ?",
                ProtectionBulkTaskStatus.VERIFYING.getCode(), LocalDateTime.now().minusMinutes(1),
                "instance-old", "token-old", "t1");

        ProtectionBulkTaskLease lease = executionService.claimNext("instance-b");
        assertThat(lease).isNotNull();
        assertThat(executionService.executeClaimed(lease)).isEqualTo(ProtectionBulkTaskStatus.READY_TO_SWITCH);
    }

    @Test
    void stopsAtBatchBoundaryWhenTaskIsCancelledAndReleasesMutex() {
        seedTask(ProtectionBulkOperationType.ENCRYPT);
        ProtectionBulkTaskLease lease = executionService.claimNext(INSTANCE);
        assertThat(taskRepository.updateStatus("t1", ProtectionBulkTaskStatus.RUNNING.getCode(),
                ProtectionBulkTaskStatus.CANCELLED.getCode())).isTrue();

        assertThat(executionService.executeClaimed(lease)).isEqualTo(ProtectionBulkTaskStatus.CANCELLED);

        ProtectedFieldBulkTask task = taskRepository.findByTaskId("t1");
        assertThat(task.getStatus()).isEqualTo(ProtectionBulkTaskStatus.CANCELLED.getCode());
        assertThat(task.getActiveScopeKey()).isNull();
        verify(converter, never()).convertBatch(anyString(), any(), any(), anyList(), any());
    }

    @Test
    void stopsWithoutAdvancingWhenLeaseIsLost() {
        seedTask(ProtectionBulkOperationType.ENCRYPT);
        ProtectionBulkTaskLease lease = executionService.claimNext(INSTANCE);
        jdbcTemplate.update("UPDATE sys_protected_field_bulk_task SET lock_token = ? WHERE task_id = ?",
                "other-token", "t1");

        assertThat(executionService.executeClaimed(lease)).isEqualTo(ProtectionBulkTaskStatus.RUNNING);

        assertThat(fieldRepository.listByTaskId("t1").get(0).getCursorRecordId()).isZero();
        verify(converter, never()).convertBatch(anyString(), any(), any(), anyList(), any());
    }

    @Test
    void failsTaskAndKeepsCursorAtLastSuccessWhenBatchIsBlocked() {
        seedTask(ProtectionBulkOperationType.DECRYPT);
        gateway.batches.add(Arrays.asList(1L, 2L));
        when(converter.convertBatch(anyString(), any(), any(), anyList(), any()))
                .thenReturn(new ProtectionBulkBatchOutcome(2, 1, 1, 0, 1L, "PROTECTION_DECRYPT_REJECTED"));

        ProtectionBulkTaskLease lease = executionService.claimNext(INSTANCE);
        assertThat(executionService.executeClaimed(lease)).isEqualTo(ProtectionBulkTaskStatus.FAILED);

        ProtectedFieldBulkTask task = taskRepository.findByTaskId("t1");
        assertThat(task.getStatus()).isEqualTo(ProtectionBulkTaskStatus.FAILED.getCode());
        assertThat(task.getActiveScopeKey()).isNull();
        ProtectedFieldBulkTaskField field = fieldRepository.listByTaskId("t1").get(0);
        assertThat(field.getDataState()).isEqualTo(ProtectionDataState.INVALID.name());
        assertThat(field.getCursorRecordId()).isEqualTo(1L);
        assertThat(field.getSuccessCount()).isEqualTo(1L);
        assertThat(field.getFailureCount()).isEqualTo(1L);
        assertThat(field.getCompleted()).isFalse();
    }

    @Test
    void failsTaskWhenOwnerTypeIsUnsupported() {
        seedTask(ProtectionBulkOperationType.ENCRYPT);
        gateway.supported = false;

        ProtectionBulkTaskLease lease = executionService.claimNext(INSTANCE);
        assertThat(executionService.executeClaimed(lease)).isEqualTo(ProtectionBulkTaskStatus.FAILED);

        assertThat(taskRepository.findByTaskId("t1").getStatus())
                .isEqualTo(ProtectionBulkTaskStatus.FAILED.getCode());
        ProtectedFieldBulkTaskField field = fieldRepository.listByTaskId("t1").get(0);
        assertThat(field.getDataState()).isEqualTo(ProtectionDataState.INVALID.name());
        assertThat(field.getIsolationCount()).isEqualTo(1L);
        verify(converter, never()).convertBatch(anyString(), any(), any(), anyList(), any());
    }

    @Test
    void doesNotClaimTaskTwiceAcrossInstances() {
        seedTask(ProtectionBulkOperationType.ENCRYPT);
        assertThat(executionService.claimNext("instance-a")).isNotNull();
        assertThat(executionService.claimNext("instance-b")).isNull();
    }

    private void seedTask(ProtectionBulkOperationType operationType) {
        assertThat(taskRepository.createIfAbsent(new ProtectedFieldBulkTask()
                .setTaskId("t1").setOperationType(operationType.getCode())
                .setScopeType("TENANT").setScopeId("tenant-a").setActiveScopeKey("ACTIVE")
                .setStatus(ProtectionBulkTaskStatus.PENDING.getCode())
                .setOperatorId("admin").setReasonCode("request")
                .setTotalCount(0L).setSuccessCount(0L).setFailureCount(0L).setIsolationCount(0L)
                .setVersion(0))).isTrue();
        assertThat(fieldRepository.insertIfAbsent(new ProtectedFieldBulkTaskField()
                .setTaskId("t1").setOwnerType("USER").setFieldCode("PHONE")
                .setDataState(ProtectionDataState.PLAIN.name())
                .setTotalCount(0L).setProcessedCount(0L).setSuccessCount(0L)
                .setFailureCount(0L).setIsolationCount(0L).setCursorRecordId(0L)
                .setCompleted(Boolean.FALSE).setVersion(0))).isTrue();
    }

    private ProtectedEntityCatalog catalog() {
        ProtectionDescriptor descriptor = new ProtectionDescriptor("user", "phoneNumber", "USER", "PHONE",
                "USER_PROFILE_WRITE", "PHONE", "PHONE", "EXACT");
        return new ProtectedEntityCatalog(Collections.singletonList(
                new ProtectedEntityDescriptor("user", "USER", Collections.singletonList(descriptor))));
    }

    /**
     * 只按预订批次返回主体 ID 的宿主端口替身。
     */
    private static final class FakeGateway implements ProtectionBulkBusinessGateway {

        private final Queue<List<Long>> batches = new LinkedList<>();
        private boolean supported = true;

        @Override
        public boolean supports(String ownerType) {
            return supported;
        }

        @Override
        public List<Long> nextOwnerIds(String ownerType, long cursorRecordId, int limit) {
            List<Long> next = batches.poll();
            return next == null ? new ArrayList<>() : next;
        }

        @Override
        public String readFieldValue(String ownerType, Long ownerId, String fieldCode) {
            return null;
        }

        @Override
        public void writeFieldValue(String ownerType, Long ownerId, String fieldCode, String value) {
            // 转换细节由转换器测试覆盖，本测试只关注调度与进度语义。
        }

        @Override
        public long countOwners(String ownerType) {
            return 2L;
        }

        @Override
        public long countProtectedFieldOwners(String ownerType, String fieldCode, String envelopePrefix) {
            return 2L;
        }

        @Override
        public long countPlainFieldOwners(String ownerType, String fieldCode, String envelopePrefix) {
            return 0L;
        }
    }
}
