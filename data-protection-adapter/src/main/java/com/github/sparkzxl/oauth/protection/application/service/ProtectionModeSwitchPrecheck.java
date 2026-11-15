package com.github.sparkzxl.oauth.protection.application.service;

import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkOperationType;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkTaskStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionFeatureStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionModeSnapshot;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionRuntimeMode;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldBulkTaskRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldBulkTask;
import com.github.sparkzxl.protection.sdk.context.TenantResolver;
import com.github.sparkzxl.protection.sdk.operation.ProtectionOperationGateway;
import com.github.sparkzxl.protection.sdk.operation.ProtectionWritePreparer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 运行模式切换前的数据状态与依赖预检。
 *
 * <p>只有预检通过才允许调用 {@code modeVersion} CAS。预检覆盖：目标模式与数据状态摘要的匹配、
 * 未结束的保护任务、确认任务的方向一致性和状态、以及切换到 {@code PROTECTED} 所需的 Embedded 依赖。
 * 缺少 Embedded 依赖、数据状态为 {@code CONVERTING/MIXED/INVALID} 或存在其他活动任务时必须保持旧模式，
 * 不得通过“稍后刷新”或配置覆盖绕过。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectionModeSwitchPrecheck {

    private final ProtectedFieldBulkTaskRepository taskRepository;
    private final TenantResolver tenantResolver;
    private final ProtectionDataStateDeriver dataStateDeriver;
    private final ObjectProvider<ProtectionOperationGateway> operationGatewayProvider;
    private final ObjectProvider<ProtectionWritePreparer> writePreparerProvider;

    /**
     * 创建切换预检器。
     *
     * @param taskRepository            任务仓储
     * @param tenantResolver            当前请求租户解析器
     * @param dataStateDeriver          数据状态摘要推导器
     * @param operationGatewayProvider  SDK 组合操作网关，DIRECT 部署下可能缺失
     * @param writePreparerProvider     SDK 保护准备器，DIRECT 部署下可能缺失
     */
    public ProtectionModeSwitchPrecheck(ProtectedFieldBulkTaskRepository taskRepository,
                                        TenantResolver tenantResolver,
                                        ProtectionDataStateDeriver dataStateDeriver,
                                        ObjectProvider<ProtectionOperationGateway> operationGatewayProvider,
                                        ObjectProvider<ProtectionWritePreparer> writePreparerProvider) {
        this.taskRepository = taskRepository;
        this.tenantResolver = tenantResolver;
        this.dataStateDeriver = dataStateDeriver;
        this.operationGatewayProvider = operationGatewayProvider;
        this.writePreparerProvider = writePreparerProvider;
    }

    /**
     * 执行切换前预检并返回服务端推导的数据状态摘要。
     *
     * @param confirmTaskId 本次确认切换的任务 ID，允许为空
     * @param current       当前运行模式快照
     * @param targetStatus  目标能力状态
     * @param targetMode    目标运行模式
     * @return 服务端推导的数据状态摘要
     */
    public ProtectionDataState verify(String confirmTaskId, ProtectionModeSnapshot current,
                                      ProtectionFeatureStatus targetStatus, ProtectionRuntimeMode targetMode) {
        if (current == null || targetStatus == null || targetMode == null) {
            throw new IllegalArgumentException("protection mode switch precheck input is incomplete");
        }
        if (targetMode == ProtectionRuntimeMode.MIGRATION) {
            throw new IllegalStateException("治理切换不接受 MIGRATION 目标模式");
        }
        ProtectionModeSnapshot.validateMatrix(targetStatus, targetMode);
        String confirm = StringUtils.isBlank(confirmTaskId) ? null : confirmTaskId.trim();
        if (confirm != null) {
            requireConfirmTask(confirm, targetMode);
        }
        if (taskRepository.hasActiveTask(confirm)) {
            throw new IllegalStateException("存在活动保护任务，禁止切换运行模式");
        }
        ProtectionDataState dataState = dataStateDeriver.derive(confirm, current.getRuntimeMode());
        validateTarget(targetMode, dataState);
        return dataState;
    }

    private void requireConfirmTask(String confirmTaskId, ProtectionRuntimeMode targetMode) {
        ProtectedFieldBulkTask task = taskRepository.findByTaskId(confirmTaskId);
        if (task == null) {
            throw new IllegalArgumentException("确认切换的任务不存在");
        }
        String tenantId = tenantResolver.getTenantId();
        if (StringUtils.isBlank(tenantId) || !tenantId.equals(task.getScopeId())) {
            throw new IllegalStateException("无权确认其他租户的保护任务");
        }
        ProtectionBulkTaskStatus status = ProtectionBulkTaskStatus.fromCode(task.getStatus());
        if (status != ProtectionBulkTaskStatus.READY_TO_SWITCH) {
            throw new IllegalStateException("任务尚未到达待切换状态，禁止确认切换");
        }
        ProtectionBulkOperationType operationType = ProtectionBulkOperationType.fromCode(task.getOperationType());
        ProtectionRuntimeMode expected = operationType == ProtectionBulkOperationType.ENCRYPT
                ? ProtectionRuntimeMode.PROTECTED : ProtectionRuntimeMode.DIRECT;
        if (expected != targetMode) {
            throw new IllegalStateException("确认任务的操作类型与目标运行模式不一致");
        }
    }

    private void validateTarget(ProtectionRuntimeMode targetMode, ProtectionDataState dataState) {
        if (targetMode == ProtectionRuntimeMode.PROTECTED) {
            if (operationGatewayProvider.getIfAvailable() == null
                    || writePreparerProvider.getIfAvailable() == null) {
                throw new IllegalStateException("缺少 Embedded 保护依赖，禁止切换到 PROTECTED");
            }
        }
        if (dataState == ProtectionDataState.CONVERTING
                || dataState == ProtectionDataState.MIXED
                || dataState == ProtectionDataState.INVALID) {
            throw new IllegalStateException("数据状态 " + dataState.name() + " 不允许切换运行模式");
        }
    }
}
