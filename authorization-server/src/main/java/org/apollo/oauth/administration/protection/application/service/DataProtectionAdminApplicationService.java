package org.apollo.oauth.administration.protection.application.service;

import org.apollo.oauth.administration.protection.application.model.ProtectionModeStatusVO;
import org.apollo.oauth.administration.protection.application.model.ProtectionModeSwitchDTO;
import org.apollo.oauth.administration.protection.application.model.ProtectionTaskCreateDTO;
import org.apollo.oauth.administration.protection.application.model.ProtectionTaskFieldVO;
import org.apollo.oauth.administration.protection.application.model.ProtectionTaskVO;
import org.apollo.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.protection.administration.application.ProtectionAdministrationOperations;
import org.apollo.oauth.protection.administration.model.ProtectionModeSwitchCommand;
import org.apollo.oauth.protection.administration.model.ProtectionModeView;
import org.apollo.oauth.protection.administration.model.ProtectionTaskCreateCommand;
import org.apollo.oauth.protection.administration.model.ProtectionTaskFieldView;
import org.apollo.oauth.protection.administration.model.ProtectionTaskView;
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

    private final ProtectionAdministrationOperations administrationOperations;
    private final AuthenticatedUserContext authenticatedUserContext;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 创建管理端应用服务。
     *
     * @param administrationOperations 管理端操作端口
     * @param authenticatedUserContext 认证用户上下文
     * @param currentTenantProvider    当前租户读取端口
     */
    public DataProtectionAdminApplicationService(ProtectionAdministrationOperations administrationOperations,
                                                 AuthenticatedUserContext authenticatedUserContext,
                                                 CurrentTenantProvider currentTenantProvider) {
        this.administrationOperations = administrationOperations;
        this.authenticatedUserContext = authenticatedUserContext;
        this.currentTenantProvider = currentTenantProvider;
    }

    /**
     * 查询当前全局模式状态。
     *
     * @return 模式状态
     */
    public ProtectionModeStatusVO modeStatus() {
        return toModeStatus(administrationOperations.modeStatus());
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
        ProtectionModeView modeView = administrationOperations.switchMode(new ProtectionModeSwitchCommand(
                dto.getExpectedVersion(), dto.getFeatureStatus(), dto.getRuntimeMode(), dto.getTaskId(),
                dto.getOperationType(), dto.getReasonCode(), authenticatedUserContext.requiredSubject(),
                dto.getApprovedBy()));
        return toModeStatus(modeView);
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
        ProtectionTaskView taskView = administrationOperations.createTask(new ProtectionTaskCreateCommand(
                authenticatedUserContext.requiredTenantId(), dto.getOperationType(),
                authenticatedUserContext.requiredSubject(), dto.getReasonCode()));
        return toTaskVO(taskView);
    }

    /**
     * 查询任务及字段进度。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    public ProtectionTaskVO getTask(String taskId) {
        return toTaskVO(administrationOperations.getTask(authenticatedUserContext.requiredTenantId(), taskId));
    }

    /**
     * 暂停运行中任务。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    public ProtectionTaskVO pauseTask(String taskId) {
        return toTaskVO(administrationOperations.pauseTask(authenticatedUserContext.requiredTenantId(), taskId));
    }

    /**
     * 恢复暂停任务。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    public ProtectionTaskVO resumeTask(String taskId) {
        return toTaskVO(administrationOperations.resumeTask(authenticatedUserContext.requiredTenantId(), taskId));
    }

    /**
     * 取消可取消任务。
     *
     * @param taskId 任务 ID
     * @return 任务视图
     */
    public ProtectionTaskVO cancelTask(String taskId) {
        return toTaskVO(administrationOperations.cancelTask(authenticatedUserContext.requiredTenantId(), taskId));
    }

    private ProtectionModeStatusVO toModeStatus(ProtectionModeView modeView) {
        return new ProtectionModeStatusVO()
                .setScopeType(modeView.getScopeType()).setScopeId(modeView.getScopeId())
                .setFeatureStatus(modeView.getFeatureStatus())
                .setRuntimeMode(modeView.getRuntimeMode())
                .setDataState(modeView.getDataState())
                .setModeVersion(modeView.getModeVersion());
    }

    private ProtectionTaskVO toTaskVO(ProtectionTaskView taskView) {
        ProtectionTaskVO task = new ProtectionTaskVO()
                .setTaskId(taskView.getTaskId()).setOperationType(taskView.getOperationType())
                .setOperationDescription(taskView.getOperationDescription())
                .setScopeType(taskView.getScopeType()).setScopeId(taskView.getScopeId())
                .setStatus(taskView.getStatus()).setStatusDescription(taskView.getStatusDescription())
                .setOwnerInstance(taskView.getOwnerInstance()).setTotalCount(taskView.getTotalCount())
                .setSuccessCount(taskView.getSuccessCount()).setFailureCount(taskView.getFailureCount())
                .setIsolationCount(taskView.getIsolationCount())
                .setStartedAt(taskView.getStartedAt()).setFinishedAt(taskView.getFinishedAt())
                .setVersion(taskView.getVersion());
        for (ProtectionTaskFieldView field : taskView.getFields()) {
            task.getFields().add(new ProtectionTaskFieldVO()
                    .setOwnerType(field.getOwnerType()).setFieldCode(field.getFieldCode())
                    .setDataState(field.getDataState()).setTotalCount(field.getTotalCount())
                    .setProcessedCount(field.getProcessedCount()).setSuccessCount(field.getSuccessCount())
                    .setFailureCount(field.getFailureCount()).setIsolationCount(field.getIsolationCount())
                    .setFailureReasonCode(field.getFailureReasonCode())
                    .setCursorRecordId(field.getCursorRecordId()).setCompleted(field.isCompleted())
                    .setVersion(field.getVersion()));
        }
        return task;
    }
}
