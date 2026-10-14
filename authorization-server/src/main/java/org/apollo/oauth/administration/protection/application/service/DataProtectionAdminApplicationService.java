package org.apollo.oauth.administration.protection.application.service;

import java.time.LocalDateTime;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.protection.application.model.ProtectionModeStatusVO;
import org.apollo.oauth.administration.protection.application.model.ProtectionModeSwitchDTO;
import org.apollo.oauth.administration.protection.application.model.ProtectionTaskCreateDTO;
import org.apollo.oauth.administration.protection.application.model.ProtectionTaskFieldVO;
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
import org.apollo.oauth.protection.task.domain.model.ProtectionBulkOperationType;
import org.apollo.oauth.protection.task.domain.model.ProtectionBulkTaskStatus;
import org.apollo.oauth.protection.task.domain.repository.ProtectedFieldBulkTaskFieldRepository;
import org.apollo.oauth.protection.task.domain.repository.ProtectedFieldBulkTaskRepository;
import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTask;
import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTaskField;
import org.apollo.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.stereotype.Service;

/**
 * 数据保护管理端应用服务。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
@Service
public class DataProtectionAdminApplicationService {

    private static final String SCOPE_TYPE = "TENANT";
    private static final String ACTIVE_SCOPE_KEY = "ACTIVE";

    private final ProtectionModeStateStore modeStateStore;
    private final ProtectionModeSwitchPrecheck modeSwitchPrecheck;
    private final ProtectedFieldBulkTaskRepository taskRepository;
    private final ProtectedFieldBulkTaskFieldRepository fieldRepository;
    private final ProtectedEntityCatalog catalog;
    private final ProtectionBulkBusinessGateway bulkBusinessGateway;
    private final AuthenticatedUserContext authenticatedUserContext;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 创建管理端应用服务。
     *
     * @param modeStateStore          模式状态存储
     * @param modeSwitchPrecheck      模式切换预检
     * @param taskRepository          任务仓储
     * @param fieldRepository         字段进度仓储
     * @param catalog                 保护目录
     * @param bulkBusinessGateway     宿主业务行访问端口
     * @param authenticatedUserContext 认证用户上下文
     * @param currentTenantProvider    当前租户读取端口
     */
    public DataProtectionAdminApplicationService(ProtectionModeStateStore modeStateStore,
                                                 ProtectionModeSwitchPrecheck modeSwitchPrecheck,
                                                 ProtectedFieldBulkTaskRepository taskRepository,
                                                 ProtectedFieldBulkTaskFieldRepository fieldRepository,
                                                 ProtectedEntityCatalog catalog,
                                                 ProtectionBulkBusinessGateway bulkBusinessGateway,
                                                 AuthenticatedUserContext authenticatedUserContext,
                                                 CurrentTenantProvider currentTenantProvider) {
        this.modeStateStore = modeStateStore;
        this.modeSwitchPrecheck = modeSwitchPrecheck;
        this.taskRepository = taskRepository;
        this.fieldRepository = fieldRepository;
        this.catalog = catalog;
        this.bulkBusinessGateway = bulkBusinessGateway;
        this.authenticatedUserContext = authenticatedUserContext;
        this.currentTenantProvider = currentTenantProvider;
    }

    /**
     * 查询当前全局模式状态。
     *
     * @return 模式状态
     */
    public ProtectionModeStatusVO modeStatus() {
        return toModeStatus(modeStateStore.requireSnapshot());
    }

    /**
     * 受控切换运行模式。
     *
     * @param dto 切换请求
     * @return 切换后状态
     */
    public ProtectionModeStatusVO switchMode(ProtectionModeSwitchDTO dto) {
        if (dto == null || dto.getExpectedVersion() == null) {
            throw new IllegalArgumentException("模式版本不能为空");
        }
        String tenantId = currentTenantProvider.currentTenantId();
        if (!OauthConstant.APP_ID_MASTER.equals(tenantId)) {
            throw new IllegalStateException("只有平台管理租户可以切换全局保护模式");
        }
        ProtectionFeatureStatus featureStatus = ProtectionFeatureStatus.from(dto.getFeatureStatus());
        ProtectionRuntimeMode runtimeMode = ProtectionRuntimeMode.from(dto.getRuntimeMode());
        // 数据状态摘要只由服务端按任务事实推导，预检未通过时保持旧模式、不执行 CAS。
        ProtectionDataState dataState = modeSwitchPrecheck.verify(dto.getTaskId(),
                modeStateStore.requireSnapshot(), featureStatus, runtimeMode);
        ProtectionModeTransitionCommand command = new ProtectionModeTransitionCommand(
                featureStatus,
                runtimeMode,
                dataState,
                required(dto.getOperationType(), "操作类型"),
                required(dto.getReasonCode(), "原因码"),
                authenticatedUserContext.requiredSubject(),
                dto.getApprovedBy(),
                "SWITCHED");
        ProtectionModeSnapshot switched = modeStateStore.compareAndSwitch(dto.getExpectedVersion(), command);
        completeConfirmedTask(dto.getTaskId());
        return toModeStatus(switched);
    }

    /**
     * 创建当前租户的一键加密/解密任务。
     *
     * @param dto 任务请求
     * @return 任务视图
     */
    public ProtectionTaskVO createTask(ProtectionTaskCreateDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("任务请求不能为空");
        }
        String tenantId = authenticatedUserContext.requiredTenantId();
        ProtectionBulkOperationType operationType = ProtectionBulkOperationType.fromCode(dto.getOperationType());
        requireConvertibleCatalog();
        ProtectedFieldBulkTask task = new ProtectedFieldBulkTask()
                .setTaskId(UUID.randomUUID().toString())
                .setOperationType(operationType.getCode())
                .setScopeType(SCOPE_TYPE).setScopeId(tenantId)
                .setActiveScopeKey(ACTIVE_SCOPE_KEY)
                .setStatus(ProtectionBulkTaskStatus.PENDING.getCode())
                .setOperatorId(authenticatedUserContext.requiredSubject())
                .setReasonCode(required(dto.getReasonCode(), "原因码"))
                .setTotalCount(0L).setSuccessCount(0L).setFailureCount(0L).setIsolationCount(0L)
                .setVersion(0);
        if (!taskRepository.createIfAbsent(task)) {
            throw new IllegalStateException("当前租户已有活动保护任务");
        }
        bootstrapTaskFields(task.getTaskId(), operationType);
        return toTaskVO(task);
    }

    /**
     * 校验当前目录中的全部保护主体类型都支持批量转换。
     *
     * <p>目录中存在宿主无法扫描或写回的主体类型时必须拒绝创建任务，而不是创建后在中途隔离字段，
     * 避免留下半量转换数据。</p>
     */
    private void requireConvertibleCatalog() {
        for (ProtectedEntityDescriptor descriptor : catalog.descriptors()) {
            if (!bulkBusinessGateway.supports(descriptor.getOwnerType())) {
                throw new IllegalStateException("存在未支持批量转换的保护主体类型：" + descriptor.getOwnerType());
            }
        }
    }

    private void completeConfirmedTask(String taskId) {
        if (StringUtils.isBlank(taskId)) {
            return;
        }
        if (!taskRepository.updateStatus(taskId.trim(), ProtectionBulkTaskStatus.READY_TO_SWITCH.getCode(),
                ProtectionBulkTaskStatus.SWITCHING.getCode())) {
            throw new IllegalStateException("任务状态已变化，无法完成切换确认");
        }
        if (!taskRepository.completeConfirmedTask(taskId.trim(), LocalDateTime.now())) {
            throw new IllegalStateException("任务状态已变化，无法完成切换确认");
        }
    }

    /**
     * 查询任务及字段进度。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    public ProtectionTaskVO getTask(String taskId) {
        ProtectedFieldBulkTask task = requireTenantTask(taskId);
        ProtectionTaskVO vo = toTaskVO(task);
        for (ProtectedFieldBulkTaskField field : fieldRepository.listByTaskId(taskId)) {
            vo.getFields().add(new ProtectionTaskFieldVO()
                    .setOwnerType(field.getOwnerType()).setFieldCode(field.getFieldCode())
                    .setDataState(field.getDataState()).setTotalCount(field.getTotalCount())
                    .setProcessedCount(field.getProcessedCount()).setSuccessCount(field.getSuccessCount())
                    .setFailureCount(field.getFailureCount()).setIsolationCount(field.getIsolationCount())
                    .setCursorRecordId(field.getCursorRecordId()).setCompleted(field.getCompleted())
                    .setVersion(field.getVersion()));
        }
        return vo;
    }

    /**
     * 暂停运行中任务。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    public ProtectionTaskVO pauseTask(String taskId) {
        return transitionTask(taskId, ProtectionBulkTaskStatus.RUNNING, ProtectionBulkTaskStatus.PAUSED);
    }

    /**
     * 恢复暂停任务。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    public ProtectionTaskVO resumeTask(String taskId) {
        return transitionTask(taskId, ProtectionBulkTaskStatus.PAUSED, ProtectionBulkTaskStatus.PENDING);
    }

    /**
     * 取消可取消任务。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    public ProtectionTaskVO cancelTask(String taskId) {
        requireTenantTask(taskId);
        for (ProtectionBulkTaskStatus status : new ProtectionBulkTaskStatus[]{
                ProtectionBulkTaskStatus.PENDING, ProtectionBulkTaskStatus.RUNNING,
                ProtectionBulkTaskStatus.PAUSED}) {
            if (taskRepository.updateStatus(taskId, status.getCode(),
                    ProtectionBulkTaskStatus.CANCELLED.getCode())) {
                return getTask(taskId);
            }
        }
        throw new IllegalStateException("任务当前状态不允许取消");
    }

    private ProtectionTaskVO transitionTask(String taskId, ProtectionBulkTaskStatus expected,
                                            ProtectionBulkTaskStatus target) {
        requireTenantTask(taskId);
        if (!taskRepository.updateStatus(taskId, expected.getCode(), target.getCode())) {
            throw new IllegalStateException("任务当前状态不允许该操作");
        }
        return getTask(taskId);
    }

    private void bootstrapTaskFields(String taskId, ProtectionBulkOperationType operationType) {
        String dataState = operationType == ProtectionBulkOperationType.ENCRYPT
                ? ProtectionDataState.PLAIN.name() : ProtectionDataState.PROTECTED.name();
        for (ProtectedEntityDescriptor descriptor : catalog.descriptors()) {
            for (org.apollo.protection.sdk.descriptor.ProtectionDescriptor field
                    : descriptor.getDescriptors()) {
                fieldRepository.insertIfAbsent(new ProtectedFieldBulkTaskField()
                        .setTaskId(taskId).setOwnerType(descriptor.getOwnerType())
                        .setFieldCode(field.getFieldCode()).setDataState(dataState)
                        .setTotalCount(0L).setProcessedCount(0L).setSuccessCount(0L)
                        .setFailureCount(0L).setIsolationCount(0L).setCursorRecordId(0L)
                        .setCompleted(Boolean.FALSE).setVersion(0));
            }
        }
    }

    private ProtectedFieldBulkTask requireTenantTask(String taskId) {
        if (StringUtils.isBlank(taskId)) {
            throw new IllegalArgumentException("任务 ID 不能为空");
        }
        ProtectedFieldBulkTask task = taskRepository.findByTaskId(taskId);
        if (task == null) {
            throw new IllegalArgumentException("任务不存在");
        }
        if (!authenticatedUserContext.requiredTenantId().equals(task.getScopeId())) {
            throw new IllegalStateException("无权访问其他租户的保护任务");
        }
        return task;
    }

    private ProtectionModeStatusVO toModeStatus(ProtectionModeSnapshot snapshot) {
        return new ProtectionModeStatusVO()
                .setScopeType(snapshot.getScopeType()).setScopeId(snapshot.getScopeId())
                .setFeatureStatus(snapshot.getFeatureStatus().name())
                .setRuntimeMode(snapshot.getRuntimeMode().name())
                .setDataState(snapshot.getDataState().name())
                .setModeVersion(snapshot.getModeVersion());
    }

    private ProtectionTaskVO toTaskVO(ProtectedFieldBulkTask task) {
        ProtectionBulkOperationType operationType =
                ProtectionBulkOperationType.fromCode(task.getOperationType());
        ProtectionBulkTaskStatus status = ProtectionBulkTaskStatus.fromCode(task.getStatus());
        return new ProtectionTaskVO()
                .setTaskId(task.getTaskId()).setOperationType(operationType.getCode())
                .setOperationDescription(operationType.getDescription())
                .setScopeType(task.getScopeType()).setScopeId(task.getScopeId())
                .setStatus(status.getCode()).setStatusDescription(status.getDescription())
                .setOwnerInstance(task.getOwnerInstance()).setTotalCount(task.getTotalCount())
                .setSuccessCount(task.getSuccessCount()).setFailureCount(task.getFailureCount())
                .setIsolationCount(task.getIsolationCount()).setStartedAt(task.getStartedAt())
                .setFinishedAt(task.getFinishedAt()).setVersion(task.getVersion());
    }

    private String required(String value, String label) {
        if (StringUtils.isBlank(value)) {
            throw new IllegalArgumentException(label + "不能为空");
        }
        return value.trim();
    }
}
