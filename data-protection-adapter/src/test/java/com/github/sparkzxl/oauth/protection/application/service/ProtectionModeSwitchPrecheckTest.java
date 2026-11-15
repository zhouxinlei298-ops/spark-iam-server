package com.github.sparkzxl.oauth.protection.application.service;

import java.util.Collections;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkOperationType;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkTaskStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionFeatureStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionModeSnapshot;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionRuntimeMode;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldBulkTaskFieldRepository;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldBulkTaskRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTask;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTaskField;
import com.github.sparkzxl.protection.sdk.context.TenantResolver;
import com.github.sparkzxl.protection.sdk.operation.ProtectionOperationGateway;
import com.github.sparkzxl.protection.sdk.operation.ProtectionWritePreparer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 运行模式切换预检测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
class ProtectionModeSwitchPrecheckTest {

    private ProtectedFieldBulkTaskRepository taskRepository;
    private ProtectedFieldBulkTaskFieldRepository fieldRepository;
    private ObjectProvider<ProtectionOperationGateway> operationGatewayProvider;
    private ObjectProvider<ProtectionWritePreparer> writePreparerProvider;
    private ProtectionModeSwitchPrecheck precheck;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        taskRepository = mock(ProtectedFieldBulkTaskRepository.class);
        fieldRepository = mock(ProtectedFieldBulkTaskFieldRepository.class);
        operationGatewayProvider = mock(ObjectProvider.class);
        writePreparerProvider = mock(ObjectProvider.class);
        when(taskRepository.findLatestTask("tenant-a")).thenReturn(null);
        TenantResolver tenantResolver = mock(TenantResolver.class);
        when(tenantResolver.getTenantId()).thenReturn("tenant-a");
        ProtectionDataStateScanner dataStateScanner = mock(ProtectionDataStateScanner.class);
        when(dataStateScanner.isTargetState("tenant-a", "USER", "PHONE", ProtectionDataState.PROTECTED))
                .thenReturn(true);
        precheck = new ProtectionModeSwitchPrecheck(taskRepository,
                tenantResolver,
                new ProtectionDataStateDeriver(taskRepository, fieldRepository,
                        dataStateScanner, tenantResolver),
                operationGatewayProvider, writePreparerProvider);
    }

    @Test
    void derivesStateFromCurrentModeWhenNoTaskExists() {
        when(operationGatewayProvider.getIfAvailable()).thenReturn(mock(ProtectionOperationGateway.class));
        when(writePreparerProvider.getIfAvailable()).thenReturn(mock(ProtectionWritePreparer.class));
        assertThat(precheck.verify(null, snapshot(ProtectionRuntimeMode.DIRECT),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED))
                .isEqualTo(ProtectionDataState.PLAIN);

        assertThat(precheck.verify(null, snapshot(ProtectionRuntimeMode.PROTECTED),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.DIRECT))
                .isEqualTo(ProtectionDataState.PROTECTED);
    }

    @Test
    void rejectsSwitchWhileAnotherActiveTaskExists() {
        when(taskRepository.hasActiveTask(null)).thenReturn(true);

        assertThatThrownBy(() -> precheck.verify(null, snapshot(ProtectionRuntimeMode.DIRECT),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("存在活动保护任务");
    }

    @Test
    void rejectsProtectedTargetWithoutEmbeddedDependency() {
        when(operationGatewayProvider.getIfAvailable()).thenReturn(null);

        assertThatThrownBy(() -> precheck.verify(null, snapshot(ProtectionRuntimeMode.DIRECT),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("缺少 Embedded 保护依赖");
    }

    @Test
    void rejectsMigrationTargetAndIllegalFeatureMatrix() {
        assertThatThrownBy(() -> precheck.verify(null, snapshot(ProtectionRuntimeMode.DIRECT),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.MIGRATION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MIGRATION");

        assertThatThrownBy(() -> precheck.verify(null, snapshot(ProtectionRuntimeMode.DIRECT),
                ProtectionFeatureStatus.DISABLED, ProtectionRuntimeMode.PROTECTED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DISABLED");
    }

    @Test
    void rejectsUnconvergedDataState() {
        ProtectedFieldBulkTask failed = task(ProtectionBulkTaskStatus.FAILED, ProtectionBulkOperationType.DECRYPT);
        when(taskRepository.findLatestTask("tenant-a")).thenReturn(failed);

        assertThatThrownBy(() -> precheck.verify(null, snapshot(ProtectionRuntimeMode.PROTECTED),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.DIRECT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INVALID");
    }

    @Test
    void rejectsConfirmTaskThatIsNotReadyToSwitchOrHasWrongDirection() {
        when(taskRepository.findByTaskId("t1")).thenReturn(task(ProtectionBulkTaskStatus.RUNNING,
                ProtectionBulkOperationType.ENCRYPT));

        assertThatThrownBy(() -> precheck.verify("t1", snapshot(ProtectionRuntimeMode.DIRECT),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("尚未到达待切换状态");

        when(taskRepository.findByTaskId("t2")).thenReturn(task(ProtectionBulkTaskStatus.READY_TO_SWITCH,
                ProtectionBulkOperationType.DECRYPT));
        assertThatThrownBy(() -> precheck.verify("t2", snapshot(ProtectionRuntimeMode.PROTECTED),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("不一致");
    }

    @Test
    void acceptsConfirmTaskAndDerivesTargetState() {
        when(operationGatewayProvider.getIfAvailable()).thenReturn(mock(ProtectionOperationGateway.class));
        when(writePreparerProvider.getIfAvailable()).thenReturn(mock(ProtectionWritePreparer.class));
        when(taskRepository.findByTaskId("t1")).thenReturn(task(ProtectionBulkTaskStatus.READY_TO_SWITCH,
                ProtectionBulkOperationType.ENCRYPT));
        when(fieldRepository.listByTaskId("t1")).thenReturn(Collections.singletonList(
                new ProtectedFieldBulkTaskField().setTaskId("t1").setOwnerType("USER").setFieldCode("PHONE")
                        .setDataState(ProtectionDataState.PROTECTED.name()).setCompleted(Boolean.TRUE)));
        when(taskRepository.hasActiveTask("t1")).thenReturn(false);

        assertThat(precheck.verify("t1", snapshot(ProtectionRuntimeMode.DIRECT),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED))
                .isEqualTo(ProtectionDataState.PROTECTED);
    }

    @Test
    void rejectsSwitchWhileOtherActiveTaskHoldsMutexEvenWithConfirmTask() {
        when(taskRepository.findByTaskId(anyString())).thenReturn(task(ProtectionBulkTaskStatus.READY_TO_SWITCH,
                ProtectionBulkOperationType.ENCRYPT));
        when(taskRepository.hasActiveTask("t1")).thenReturn(true);

        assertThatThrownBy(() -> precheck.verify("t1", snapshot(ProtectionRuntimeMode.DIRECT),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("存在活动保护任务");
    }

    @Test
    void rejectsConfirmTaskBelongingToAnotherTenant() {
        when(taskRepository.findByTaskId("t1")).thenReturn(task(ProtectionBulkTaskStatus.READY_TO_SWITCH,
                ProtectionBulkOperationType.ENCRYPT).setScopeId("tenant-b"));

        assertThatThrownBy(() -> precheck.verify("t1", snapshot(ProtectionRuntimeMode.DIRECT),
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("无权确认其他租户");
    }

    private ProtectionModeSnapshot snapshot(ProtectionRuntimeMode mode) {
        return new ProtectionModeSnapshot("GLOBAL", "GLOBAL", ProtectionFeatureStatus.ENABLED, mode,
                mode == ProtectionRuntimeMode.PROTECTED
                        ? ProtectionDataState.PROTECTED : ProtectionDataState.PLAIN, 1L);
    }

    private ProtectedFieldBulkTask task(ProtectionBulkTaskStatus status, ProtectionBulkOperationType operationType) {
        return new ProtectedFieldBulkTask().setTaskId("t1").setScopeType("TENANT").setScopeId("tenant-a")
                .setActiveScopeKey("ACTIVE").setStatus(status.getCode()).setOperationType(operationType.getCode());
    }
}
