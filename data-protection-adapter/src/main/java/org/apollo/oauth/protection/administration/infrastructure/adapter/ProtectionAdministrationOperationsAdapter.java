package org.apollo.oauth.protection.administration.infrastructure.adapter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.protection.administration.application.ProtectionAdministrationOperations;
import org.apollo.oauth.protection.administration.model.ProtectionModeSwitchCommand;
import org.apollo.oauth.protection.administration.model.ProtectionModeView;
import org.apollo.oauth.protection.administration.model.ProtectionTaskCreateCommand;
import org.apollo.oauth.protection.administration.model.ProtectionTaskFieldView;
import org.apollo.oauth.protection.administration.model.ProtectionTaskView;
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
import org.apollo.oauth.protection.task.domain.model.ProtectionBulkOperationType;
import org.apollo.oauth.protection.task.domain.model.ProtectionBulkTaskStatus;
import org.apollo.oauth.protection.task.domain.repository.ProtectedFieldBulkTaskFieldRepository;
import org.apollo.oauth.protection.task.domain.repository.ProtectedFieldBulkTaskRepository;
import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTask;
import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTaskField;
import org.springframework.stereotype.Component;

/**
 * 数据保护管理端操作适配器。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectionAdministrationOperationsAdapter implements ProtectionAdministrationOperations {

    private static final String SCOPE_TYPE = "TENANT";
    private static final String ACTIVE_SCOPE_KEY = "ACTIVE";

    private final ProtectionModeStateStore modeStateStore;
    private final ProtectionModeSwitchPrecheck modeSwitchPrecheck;
    private final ProtectedFieldBulkTaskRepository taskRepository;
    private final ProtectedFieldBulkTaskFieldRepository fieldRepository;
    private final ProtectedEntityCatalog catalog;
    private final ProtectionBulkBusinessGateway bulkBusinessGateway;

    /**
     * 创建管理端操作适配器。
     *
     * @param modeStateStore       模式状态存储
     * @param modeSwitchPrecheck   模式切换预检
     * @param taskRepository       任务仓储
     * @param fieldRepository      字段进度仓储
     * @param catalog              保护目录
     * @param bulkBusinessGateway  宿主业务行访问端口
     */
    public ProtectionAdministrationOperationsAdapter(ProtectionModeStateStore modeStateStore,
                                                     ProtectionModeSwitchPrecheck modeSwitchPrecheck,
                                                     ProtectedFieldBulkTaskRepository taskRepository,
                                                     ProtectedFieldBulkTaskFieldRepository fieldRepository,
                                                     ProtectedEntityCatalog catalog,
                                                     ProtectionBulkBusinessGateway bulkBusinessGateway) {
        this.modeStateStore = modeStateStore;
        this.modeSwitchPrecheck = modeSwitchPrecheck;
        this.taskRepository = taskRepository;
        this.fieldRepository = fieldRepository;
        this.catalog = catalog;
        this.bulkBusinessGateway = bulkBusinessGateway;
    }

    @Override
    public ProtectionModeView modeStatus() {
        return toModeView(modeStateStore.requireSnapshot());
    }

    @Override
    public ProtectionModeView switchMode(ProtectionModeSwitchCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("模式切换命令不能为空");
        }
        ProtectionFeatureStatus featureStatus = ProtectionFeatureStatus.from(command.getFeatureStatus());
        ProtectionRuntimeMode runtimeMode = ProtectionRuntimeMode.from(command.getRuntimeMode());
        ProtectionDataState dataState = modeSwitchPrecheck.verify(command.getConfirmTaskId(),
                modeStateStore.requireSnapshot(), featureStatus, runtimeMode);
        ProtectionModeTransitionCommand transition = new ProtectionModeTransitionCommand(
                featureStatus,
                runtimeMode,
                dataState,
                required(command.getOperationType(), "操作类型"),
                required(command.getReasonCode(), "原因码"),
                required(command.getOperatorId(), "操作者"),
                command.getApprovedBy(),
                "SWITCHED");
        ProtectionModeSnapshot switched = modeStateStore.compareAndSwitch(command.getExpectedVersion(), transition);
        completeConfirmedTask(command.getConfirmTaskId());
        return toModeView(switched);
    }

    @Override
    public ProtectionTaskView createTask(ProtectionTaskCreateCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("任务请求不能为空");
        }
        String tenantId = required(command.getTenantId(), "租户");
        ProtectionBulkOperationType operationType = ProtectionBulkOperationType.fromCode(command.getOperationType());
        requireConvertibleCatalog();
        ProtectedFieldBulkTask task = new ProtectedFieldBulkTask()
                .setTaskId(UUID.randomUUID().toString())
                .setOperationType(operationType.getCode())
                .setScopeType(SCOPE_TYPE).setScopeId(tenantId)
                .setActiveScopeKey(ACTIVE_SCOPE_KEY)
                .setStatus(ProtectionBulkTaskStatus.PENDING.getCode())
                .setOperatorId(required(command.getOperatorId(), "操作者"))
                .setReasonCode(required(command.getReasonCode(), "原因码"))
                .setTotalCount(0L).setSuccessCount(0L).setFailureCount(0L).setIsolationCount(0L)
                .setVersion(0);
        if (!taskRepository.createIfAbsent(task)) {
            throw new IllegalStateException("当前租户已有活动保护任务");
        }
        bootstrapTaskFields(task.getTaskId(), operationType);
        return toTaskView(task);
    }

    @Override
    public ProtectionTaskView getTask(String tenantId, String taskId) {
        ProtectedFieldBulkTask task = requireTenantTask(tenantId, taskId);
        ProtectionTaskView taskView = toTaskView(task);
        List<ProtectionTaskFieldView> fields = new ArrayList<>();
        for (ProtectedFieldBulkTaskField field : fieldRepository.listByTaskId(taskId)) {
            fields.add(new ProtectionTaskFieldView(field.getOwnerType(), field.getFieldCode(),
                    field.getDataState(), longValue(field.getTotalCount()), longValue(field.getProcessedCount()),
                    longValue(field.getSuccessCount()), longValue(field.getFailureCount()),
                    longValue(field.getIsolationCount()), field.getFailureReasonCode(), field.getCursorRecordId(),
                    Boolean.TRUE.equals(field.getCompleted()), intValue(field.getVersion())));
        }
        return new ProtectionTaskView(taskView.getTaskId(), taskView.getOperationType(),
                taskView.getOperationDescription(), taskView.getScopeType(), taskView.getScopeId(),
                taskView.getStatus(), taskView.getStatusDescription(), taskView.getOwnerInstance(),
                taskView.getTotalCount(), taskView.getSuccessCount(), taskView.getFailureCount(),
                taskView.getIsolationCount(), taskView.getStartedAt(), taskView.getFinishedAt(),
                taskView.getVersion(), fields);
    }

    @Override
    public ProtectionTaskView pauseTask(String tenantId, String taskId) {
        return transitionTask(tenantId, taskId, ProtectionBulkTaskStatus.RUNNING,
                ProtectionBulkTaskStatus.PAUSED);
    }

    @Override
    public ProtectionTaskView resumeTask(String tenantId, String taskId) {
        return transitionTask(tenantId, taskId, ProtectionBulkTaskStatus.PAUSED,
                ProtectionBulkTaskStatus.PENDING);
    }

    @Override
    public ProtectionTaskView cancelTask(String tenantId, String taskId) {
        requireTenantTask(tenantId, taskId);
        for (ProtectionBulkTaskStatus status : new ProtectionBulkTaskStatus[]{
                ProtectionBulkTaskStatus.PENDING, ProtectionBulkTaskStatus.RUNNING,
                ProtectionBulkTaskStatus.PAUSED}) {
            if (taskRepository.updateStatus(taskId, status.getCode(), ProtectionBulkTaskStatus.CANCELLED.getCode())) {
                return getTask(tenantId, taskId);
            }
        }
        throw new IllegalStateException("任务当前状态不允许取消");
    }

    private ProtectionTaskView transitionTask(String tenantId, String taskId, ProtectionBulkTaskStatus expected,
                                              ProtectionBulkTaskStatus target) {
        requireTenantTask(tenantId, taskId);
        if (!taskRepository.updateStatus(taskId, expected.getCode(), target.getCode())) {
            throw new IllegalStateException("任务当前状态不允许该操作");
        }
        return getTask(tenantId, taskId);
    }

    private void completeConfirmedTask(String taskId) {
        if (StringUtils.isBlank(taskId)) {
            return;
        }
        String confirmTaskId = taskId.trim();
        if (!taskRepository.updateStatus(confirmTaskId, ProtectionBulkTaskStatus.READY_TO_SWITCH.getCode(),
                ProtectionBulkTaskStatus.SWITCHING.getCode())) {
            throw new IllegalStateException("任务状态已变化，无法完成切换确认");
        }
        if (!taskRepository.completeConfirmedTask(confirmTaskId, LocalDateTime.now())) {
            throw new IllegalStateException("任务状态已变化，无法完成切换确认");
        }
    }

    private void requireConvertibleCatalog() {
        for (ProtectedEntityDescriptor descriptor : catalog.descriptors()) {
            if (!bulkBusinessGateway.supports(descriptor.getOwnerType())) {
                throw new IllegalStateException("存在未支持批量转换的保护主体类型：" + descriptor.getOwnerType());
            }
        }
    }

    private void bootstrapTaskFields(String taskId, ProtectionBulkOperationType operationType) {
        String dataState = operationType == ProtectionBulkOperationType.ENCRYPT
                ? ProtectionDataState.PLAIN.name() : ProtectionDataState.PROTECTED.name();
        for (ProtectedEntityDescriptor descriptor : catalog.descriptors()) {
            long totalCount = bulkBusinessGateway.countOwners(descriptor.getOwnerType());
            for (org.apollo.protection.sdk.descriptor.ProtectionDescriptor field : descriptor.getDescriptors()) {
                fieldRepository.insertIfAbsent(new ProtectedFieldBulkTaskField()
                        .setTaskId(taskId).setOwnerType(descriptor.getOwnerType())
                        .setFieldCode(field.getFieldCode()).setDataState(dataState)
                        .setTotalCount(totalCount).setProcessedCount(0L).setSuccessCount(0L)
                        .setFailureCount(0L).setIsolationCount(0L).setCursorRecordId(0L)
                        .setCompleted(Boolean.FALSE).setVersion(0));
            }
        }
    }

    private ProtectedFieldBulkTask requireTenantTask(String tenantId, String taskId) {
        String requiredTenantId = required(tenantId, "租户");
        if (StringUtils.isBlank(taskId)) {
            throw new IllegalArgumentException("任务 ID 不能为空");
        }
        ProtectedFieldBulkTask task = taskRepository.findByTaskId(taskId);
        if (task == null) {
            throw new IllegalArgumentException("任务不存在");
        }
        if (!requiredTenantId.equals(task.getScopeId())) {
            throw new IllegalStateException("无权访问其他租户的保护任务");
        }
        return task;
    }

    private ProtectionModeView toModeView(ProtectionModeSnapshot snapshot) {
        return new ProtectionModeView(snapshot.getScopeType(), snapshot.getScopeId(),
                snapshot.getFeatureStatus().name(), snapshot.getRuntimeMode().name(),
                snapshot.getDataState().name(), snapshot.getModeVersion());
    }

    private ProtectionTaskView toTaskView(ProtectedFieldBulkTask task) {
        ProtectionBulkOperationType operationType = ProtectionBulkOperationType.fromCode(task.getOperationType());
        ProtectionBulkTaskStatus status = ProtectionBulkTaskStatus.fromCode(task.getStatus());
        return new ProtectionTaskView(task.getTaskId(), operationType.getCode(), operationType.getDescription(),
                task.getScopeType(), task.getScopeId(), status.getCode(), status.getDescription(),
                task.getOwnerInstance(), longValue(task.getTotalCount()), longValue(task.getSuccessCount()),
                longValue(task.getFailureCount()), longValue(task.getIsolationCount()),
                task.getStartedAt(), task.getFinishedAt(), intValue(task.getVersion()), new ArrayList<>());
    }

    private String required(String value, String label) {
        if (StringUtils.isBlank(value)) {
            throw new IllegalArgumentException(label + "不能为空");
        }
        return value.trim();
    }

    private long longValue(Long value) {
        return value == null ? 0L : value;
    }

    private int intValue(Integer value) {
        return value == null ? 0 : value;
    }
}
