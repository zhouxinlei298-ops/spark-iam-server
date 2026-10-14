package org.apollo.oauth.administration.protection.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import org.apollo.oauth.administration.protection.application.model.ProtectionModeSwitchDTO;
import org.apollo.oauth.administration.protection.application.model.ProtectionTaskCreateDTO;
import org.apollo.oauth.administration.protection.application.model.ProtectionTaskVO;
import org.apollo.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.protection.catalog.ProtectedEntityCatalog;
import org.apollo.oauth.protection.catalog.ProtectedEntityDescriptor;
import org.apollo.oauth.protection.mode.application.service.ProtectionModeStateStore;
import org.apollo.oauth.protection.mode.application.service.ProtectionModeSwitchPrecheck;
import org.apollo.oauth.protection.mode.domain.model.ProtectionDataState;
import org.apollo.oauth.protection.mode.domain.model.ProtectionFeatureStatus;
import org.apollo.oauth.protection.mode.domain.model.ProtectionModeSnapshot;
import org.apollo.oauth.protection.mode.domain.model.ProtectionModeTransitionCommand;
import org.apollo.oauth.protection.mode.domain.model.ProtectionRuntimeMode;
import org.apollo.oauth.protection.task.application.service.ProtectionBulkBusinessGateway;
import org.apollo.oauth.protection.task.domain.repository.ProtectedFieldBulkTaskFieldRepository;
import org.apollo.oauth.protection.task.domain.repository.ProtectedFieldBulkTaskRepository;
import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTask;
import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTaskField;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 数据保护管理端应用服务测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class DataProtectionAdminApplicationServiceTest {

    private final ProtectionModeStateStore modeStateStore = mock(ProtectionModeStateStore.class);
    private final ProtectionModeSwitchPrecheck modeSwitchPrecheck = mock(ProtectionModeSwitchPrecheck.class);
    private final ProtectedFieldBulkTaskRepository taskRepository = mock(ProtectedFieldBulkTaskRepository.class);
    private final ProtectedFieldBulkTaskFieldRepository fieldRepository =
            mock(ProtectedFieldBulkTaskFieldRepository.class);
    private final ProtectedEntityCatalog catalog = mock(ProtectedEntityCatalog.class);
    private final ProtectionBulkBusinessGateway bulkBusinessGateway = mock(ProtectionBulkBusinessGateway.class);
    private final AuthenticatedUserContext authenticatedUserContext = mock(AuthenticatedUserContext.class);
    private final CurrentTenantProvider currentTenantProvider = mock(CurrentTenantProvider.class);

    private DataProtectionAdminApplicationService service;

    @BeforeEach
    void setUp() {
        service = new DataProtectionAdminApplicationService(modeStateStore, modeSwitchPrecheck, taskRepository,
                fieldRepository, catalog, bulkBusinessGateway, authenticatedUserContext, currentTenantProvider);
    }

    @Test
    void createTaskBootstrapsTenantScopedFieldProgress() {
        when(authenticatedUserContext.requiredTenantId()).thenReturn("tenant-a");
        when(authenticatedUserContext.requiredSubject()).thenReturn("admin-subject");
        when(taskRepository.createIfAbsent(any(ProtectedFieldBulkTask.class))).thenReturn(true);
        when(bulkBusinessGateway.supports("USER")).thenReturn(true);
        when(catalog.descriptors()).thenReturn(Collections.singletonList(new ProtectedEntityDescriptor(
                "user", "USER", Collections.singletonList(new ProtectionDescriptor("user", "phoneNumber",
                "USER", "PHONE", "USER_PROFILE_WRITE", "PHONE", "PHONE", "EXACT")))));

        ProtectionTaskVO task = service.createTask(new ProtectionTaskCreateDTO()
                .setOperationType("ENCRYPT").setReasonCode("local-rehearsal"));

        assertThat(task.getStatus()).isEqualTo("PENDING");
        assertThat(task.getScopeId()).isEqualTo("tenant-a");
        ArgumentCaptor<ProtectedFieldBulkTaskField> field =
                ArgumentCaptor.forClass(ProtectedFieldBulkTaskField.class);
        verify(fieldRepository).insertIfAbsent(field.capture());
        assertThat(field.getValue().getOwnerType()).isEqualTo("USER");
        assertThat(field.getValue().getFieldCode()).isEqualTo("PHONE");
        assertThat(field.getValue().getDataState()).isEqualTo(ProtectionDataState.PLAIN.name());
    }

    @Test
    void createTaskFailsClosedWhenCatalogOwnerTypeIsNotConvertible() {
        when(authenticatedUserContext.requiredTenantId()).thenReturn("tenant-a");
        when(authenticatedUserContext.requiredSubject()).thenReturn("admin-subject");
        when(catalog.descriptors()).thenReturn(Collections.singletonList(new ProtectedEntityDescriptor(
                "enterpriseAuth", "ENTERPRISE_AUTH", Collections.singletonList(new ProtectionDescriptor(
                "enterpriseAuth", "applyUserPhone", "ENTERPRISE_AUTH", "APPLY_USER_PHONE",
                "ENTERPRISE_AUTH_WRITE", "PHONE", "PHONE", "EXACT")))));
        when(bulkBusinessGateway.supports("ENTERPRISE_AUTH")).thenReturn(false);

        assertThatThrownBy(() -> service.createTask(new ProtectionTaskCreateDTO()
                .setOperationType("ENCRYPT").setReasonCode("local-rehearsal")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("未支持批量转换");
    }

    @Test
    void createTaskFailsClosedWhenTenantHasActiveTask() {
        when(authenticatedUserContext.requiredTenantId()).thenReturn("tenant-a");
        when(authenticatedUserContext.requiredSubject()).thenReturn("admin-subject");
        when(taskRepository.createIfAbsent(any(ProtectedFieldBulkTask.class))).thenReturn(false);

        assertThatThrownBy(() -> service.createTask(new ProtectionTaskCreateDTO()
                .setOperationType("DECRYPT").setReasonCode("local-rehearsal")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("当前租户已有活动保护任务");
    }

    @Test
    void switchModeUsesMasterTenantAndVersionCas() {
        when(currentTenantProvider.currentTenantId()).thenReturn("master");
        when(authenticatedUserContext.requiredSubject()).thenReturn("admin-subject");
        when(modeStateStore.requireSnapshot()).thenReturn(new ProtectionModeSnapshot("GLOBAL", "GLOBAL",
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.DIRECT,
                ProtectionDataState.PLAIN, 3L));
        when(modeSwitchPrecheck.verify(isNull(), any(ProtectionModeSnapshot.class),
                eq(ProtectionFeatureStatus.ENABLED), eq(ProtectionRuntimeMode.PROTECTED)))
                .thenReturn(ProtectionDataState.PLAIN);
        ProtectionModeSnapshot switched = new ProtectionModeSnapshot("GLOBAL", "GLOBAL",
                ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED,
                ProtectionDataState.PROTECTED, 4L);
        when(modeStateStore.compareAndSwitch(eq(3L), any(ProtectionModeTransitionCommand.class)))
                .thenReturn(switched);

        assertThat(service.switchMode(new ProtectionModeSwitchDTO().setExpectedVersion(3L)
                .setFeatureStatus("ENABLED").setRuntimeMode("PROTECTED")
                .setOperationType("SWITCH_PROTECTED").setReasonCode("release")).getModeVersion())
                .isEqualTo(4L);
        verify(modeStateStore).compareAndSwitch(eq(3L), any(ProtectionModeTransitionCommand.class));
    }
}
