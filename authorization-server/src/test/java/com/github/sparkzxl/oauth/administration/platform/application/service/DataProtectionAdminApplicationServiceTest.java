package com.github.sparkzxl.oauth.administration.platform.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectionModeSwitchDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectionTaskCreateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectionTaskVO;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionAdministrationOperations;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeSwitchCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionModeView;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionTaskCreateCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionTaskFieldView;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionTaskView;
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

    private final ProtectionAdministrationOperations administrationOperations =
            mock(ProtectionAdministrationOperations.class);
    private final AuthenticatedUserContext authenticatedUserContext = mock(AuthenticatedUserContext.class);
    private final CurrentTenantProvider currentTenantProvider = mock(CurrentTenantProvider.class);

    private DataProtectionAdminApplicationService service;

    @BeforeEach
    void setUp() {
        service = new DataProtectionAdminApplicationService(administrationOperations,
                authenticatedUserContext, currentTenantProvider);
    }

    @Test
    void createTaskPassesExplicitTenantAndOperatorAndMapsFieldProgress() {
        when(authenticatedUserContext.requiredTenantId()).thenReturn("tenant-a");
        when(authenticatedUserContext.requiredSubject()).thenReturn("admin-subject");
        when(administrationOperations.createTask(any(ProtectionTaskCreateCommand.class))).thenReturn(taskView());

        ProtectionTaskVO task = service.createTask(new ProtectionTaskCreateDTO()
                .setOperationType("ENCRYPT").setReasonCode("local-rehearsal"));

        assertThat(task.getStatus()).isEqualTo("PENDING");
        assertThat(task.getScopeId()).isEqualTo("tenant-a");
        assertThat(task.getFields()).hasSize(1);
        assertThat(task.getFields().get(0).getDataState()).isEqualTo("PLAIN");
        ArgumentCaptor<ProtectionTaskCreateCommand> commandCaptor =
                ArgumentCaptor.forClass(ProtectionTaskCreateCommand.class);
        verify(administrationOperations).createTask(commandCaptor.capture());
        assertThat(commandCaptor.getValue().getTenantId()).isEqualTo("tenant-a");
        assertThat(commandCaptor.getValue().getOperatorId()).isEqualTo("admin-subject");
        assertThat(commandCaptor.getValue().getOperationType()).isEqualTo("ENCRYPT");
    }

    @Test
    void rejectsMissingTaskRequestBeforePortAccess() {
        assertThatThrownBy(() -> service.createTask(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("任务请求不能为空");
        verify(administrationOperations, never()).createTask(any(ProtectionTaskCreateCommand.class));
    }

    @Test
    void switchModeUsesMasterTenantAndMapsCasResult() {
        when(currentTenantProvider.currentTenantId()).thenReturn("master");
        lenient().when(currentTenantProvider.currentActorTenantId()).thenReturn("master");
        when(authenticatedUserContext.requiredSubject()).thenReturn("admin-subject");
        when(administrationOperations.switchMode(any(ProtectionModeSwitchCommand.class)))
                .thenReturn(new ProtectionModeView("GLOBAL", "GLOBAL", "ENABLED", "PROTECTED",
                        "PROTECTED", 4L));

        assertThat(service.switchMode(new ProtectionModeSwitchDTO().setExpectedVersion(3L)
                .setFeatureStatus("ENABLED").setRuntimeMode("PROTECTED")
                .setOperationType("SWITCH_PROTECTED").setReasonCode("release")).getModeVersion())
                .isEqualTo(4L);
        ArgumentCaptor<ProtectionModeSwitchCommand> commandCaptor =
                ArgumentCaptor.forClass(ProtectionModeSwitchCommand.class);
        verify(administrationOperations).switchMode(commandCaptor.capture());
        assertThat(commandCaptor.getValue().getExpectedVersion()).isEqualTo(3L);
        assertThat(commandCaptor.getValue().getOperatorId()).isEqualTo("admin-subject");
    }

    @Test
    void switchModeRejectsNonMasterTenantBeforePortAccess() {
        when(currentTenantProvider.currentTenantId()).thenReturn("tenant-a");
        lenient().when(currentTenantProvider.currentActorTenantId()).thenReturn("tenant-a");

        assertThatThrownBy(() -> service.switchMode(new ProtectionModeSwitchDTO().setExpectedVersion(3L)
                .setFeatureStatus("ENABLED").setRuntimeMode("PROTECTED")
                .setOperationType("SWITCH_PROTECTED").setReasonCode("release")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("只有平台管理租户");
        verify(administrationOperations, never()).switchMode(any(ProtectionModeSwitchCommand.class));
    }

    private ProtectionTaskView taskView() {
        ProtectionTaskFieldView field = new ProtectionTaskFieldView("USER", "PHONE", "PLAIN",
                10L, 0L, 0L, 0L, 0L, null, 0L, false, 0);
        return new ProtectionTaskView("task-1", "ENCRYPT", "加密", "TENANT", "tenant-a",
                "PENDING", "待执行", null, 10L, 0L, 0L, 0L,
                LocalDateTime.of(2026, 10, 14, 10, 0), null, 0,
                Collections.singletonList(field));
    }
}
