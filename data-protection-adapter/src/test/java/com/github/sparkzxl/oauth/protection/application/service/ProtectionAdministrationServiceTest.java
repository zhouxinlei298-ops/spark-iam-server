package com.github.sparkzxl.oauth.protection.application.service;

import java.util.Collections;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeSwitchCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeTransitionCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeView;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionTaskCreateCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionTaskView;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionBulkBusinessGateway;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionModeStateStore;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityCatalog;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityDescriptor;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkTaskStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionFeatureStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionModeSnapshot;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionRuntimeMode;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldBulkTaskFieldRepository;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldBulkTaskRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTask;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTaskField;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据保护管理端操作适配器测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
class ProtectionAdministrationServiceTest {

    private final ProtectionModeStateStore modeStateStore = mock(ProtectionModeStateStore.class);
    private final ProtectionModeSwitchPrecheck modeSwitchPrecheck = mock(ProtectionModeSwitchPrecheck.class);
    private final ProtectedFieldBulkTaskRepository taskRepository = mock(ProtectedFieldBulkTaskRepository.class);
    private final ProtectedFieldBulkTaskFieldRepository fieldRepository =
            mock(ProtectedFieldBulkTaskFieldRepository.class);
    private final ProtectedEntityCatalog catalog = mock(ProtectedEntityCatalog.class);
    private final ProtectionBulkBusinessGateway bulkBusinessGateway = mock(ProtectionBulkBusinessGateway.class);

    private ProtectionAdministrationService adapter;

    @BeforeEach
    void setUp() {
        adapter = new ProtectionAdministrationService(modeStateStore, modeSwitchPrecheck,
                taskRepository, fieldRepository, catalog, bulkBusinessGateway);
    }

    @Test
    void createTaskBootstrapsTenantScopedFieldProgress() {
        when(taskRepository.createIfAbsent(any(ProtectedFieldBulkTask.class))).thenReturn(true);
        when(bulkBusinessGateway.supports("USER")).thenReturn(true);
        when(bulkBusinessGateway.countOwners("USER")).thenReturn(3L);
        when(catalog.descriptors()).thenReturn(Collections.singletonList(new ProtectedEntityDescriptor(
                "user", "USER", Collections.singletonList(new ProtectionDescriptor("user", "phoneNumber",
                "USER", "PHONE", "USER_PROFILE_WRITE", "PHONE", "PHONE", "EXACT")))));

        ProtectionTaskView task = adapter.createTask(new ProtectionTaskCreateCommand("tenant-a",
                "ENCRYPT", "admin-subject", "local-rehearsal"));

        assertThat(task.getStatus()).isEqualTo("PENDING");
        assertThat(task.getScopeId()).isEqualTo("tenant-a");
        ArgumentCaptor<ProtectedFieldBulkTaskField> field =
                ArgumentCaptor.forClass(ProtectedFieldBulkTaskField.class);
        verify(fieldRepository).insertIfAbsent(field.capture());
        assertThat(field.getValue().getOwnerType()).isEqualTo("USER");
        assertThat(field.getValue().getFieldCode()).isEqualTo("PHONE");
        assertThat(field.getValue().getDataState()).isEqualTo(ProtectionDataState.PLAIN.name());
        assertThat(field.getValue().getTotalCount()).isEqualTo(3L);
    }

    @Test
    void createTaskFailsClosedWhenCatalogOwnerTypeIsNotConvertible() {
        when(catalog.descriptors()).thenReturn(Collections.singletonList(new ProtectedEntityDescriptor(
                "enterpriseAuth", "ENTERPRISE_AUTH", Collections.singletonList(new ProtectionDescriptor(
                "enterpriseAuth", "applyUserPhone", "ENTERPRISE_AUTH", "APPLY_USER_PHONE",
                "ENTERPRISE_AUTH_WRITE", "PHONE", "PHONE", "EXACT")))));
        when(bulkBusinessGateway.supports("ENTERPRISE_AUTH")).thenReturn(false);

        assertThatThrownBy(() -> adapter.createTask(new ProtectionTaskCreateCommand("tenant-a",
                "ENCRYPT", "admin-subject", "local-rehearsal")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("未支持批量转换");
        verify(taskRepository, never()).createIfAbsent(any(ProtectedFieldBulkTask.class));
    }

    @Test
    void createTaskFailsClosedWhenTenantHasActiveTask() {
        when(catalog.descriptors()).thenReturn(Collections.emptyList());
        when(taskRepository.createIfAbsent(any(ProtectedFieldBulkTask.class))).thenReturn(false);

        assertThatThrownBy(() -> adapter.createTask(new ProtectionTaskCreateCommand("tenant-a",
                "DECRYPT", "admin-subject", "local-rehearsal")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("当前租户已有活动保护任务");
    }

    @Test
    void switchModeUsesVersionCasAndCompletesConfirmTask() {
        when(modeStateStore.requireSnapshot()).thenReturn(new ProtectionModeSnapshot("GLOBAL", "GLOBAL",
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.DIRECT,
                ProtectionDataState.PLAIN, 3L));
        when(modeSwitchPrecheck.verify(eq("task-1"), any(ProtectionModeSnapshot.class),
                eq(ProtectionFeatureStatus.ENABLED), eq(ProtectionRuntimeMode.PROTECTED)))
                .thenReturn(ProtectionDataState.PLAIN);
        when(modeStateStore.compareAndSwitch(eq(3L), any(ProtectionModeTransitionCommand.class)))
                .thenReturn(new ProtectionModeSnapshot("GLOBAL", "GLOBAL",
                        ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED,
                        ProtectionDataState.PROTECTED, 4L));
        when(taskRepository.updateStatus("task-1", ProtectionBulkTaskStatus.READY_TO_SWITCH.getCode(),
                ProtectionBulkTaskStatus.SWITCHING.getCode())).thenReturn(true);
        when(taskRepository.completeConfirmedTask(eq("task-1"), any())).thenReturn(true);

        ProtectionModeView view = adapter.switchMode(new ProtectionModeSwitchCommand(3L, "ENABLED",
                "PROTECTED", "task-1", "SWITCH_PROTECTED", "release", "admin-subject", "approver"));

        assertThat(view.getModeVersion()).isEqualTo(4L);
        assertThat(view.getRuntimeMode()).isEqualTo("PROTECTED");
        verify(modeStateStore).compareAndSwitch(eq(3L), any(ProtectionModeTransitionCommand.class));
        verify(taskRepository).completeConfirmedTask(eq("task-1"), any());
    }

    @Test
    void getTaskRejectsOtherTenant() {
        when(taskRepository.findByTaskId("task-1")).thenReturn(new ProtectedFieldBulkTask()
                .setTaskId("task-1").setScopeId("tenant-b").setOperationType("ENCRYPT")
                .setScopeType("TENANT").setStatus(ProtectionBulkTaskStatus.PENDING.getCode())
                .setTotalCount(0L).setSuccessCount(0L).setFailureCount(0L).setIsolationCount(0L)
                .setVersion(0));

        assertThatThrownBy(() -> adapter.getTask("tenant-a", "task-1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("无权访问其他租户");
    }
}
