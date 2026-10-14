package org.apollo.oauth.protection.mode.application.service;

import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.protection.mode.domain.model.ProtectionDataState;
import org.apollo.oauth.protection.mode.domain.model.ProtectionRuntimeMode;
import org.apollo.oauth.protection.task.domain.model.ProtectionBulkOperationType;
import org.apollo.oauth.protection.task.domain.model.ProtectionBulkTaskStatus;
import org.apollo.oauth.protection.task.domain.repository.ProtectedFieldBulkTaskFieldRepository;
import org.apollo.oauth.protection.task.domain.repository.ProtectedFieldBulkTaskRepository;
import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTask;
import org.apollo.oauth.protection.task.infrastructure.entity.ProtectedFieldBulkTaskField;
import org.springframework.stereotype.Component;

/**
 * 保护数据状态摘要推导。
 *
 * <p>摘要按任务事实推导，而不是由请求方提交：确认任务存在未完成或隔离字段时为 {@code CONVERTING} 或
 * {@code INVALID}；否则以最近一次任务的操作类型推导目标形态。没有任何任务时，摘要跟随当前运行模式。
 * 该摘要只用于路由和切换预检，不替代按 {@code tenant_id + owner_type + field_code} 的明细状态。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectionDataStateDeriver {

    private final ProtectedFieldBulkTaskRepository taskRepository;
    private final ProtectedFieldBulkTaskFieldRepository fieldRepository;

    /**
     * 创建数据状态摘要推导器。
     *
     * @param taskRepository  任务仓储
     * @param fieldRepository 字段进度仓储
     */
    public ProtectionDataStateDeriver(ProtectedFieldBulkTaskRepository taskRepository,
                                      ProtectedFieldBulkTaskFieldRepository fieldRepository) {
        this.taskRepository = taskRepository;
        this.fieldRepository = fieldRepository;
    }

    /**
     * 推导当前切换范围内的数据状态摘要。
     *
     * @param confirmTaskId 本次确认切换的任务 ID，允许为空
     * @param currentMode   当前运行模式，用于没有任务事实时的兜底
     * @return 数据状态摘要
     */
    public ProtectionDataState derive(String confirmTaskId, ProtectionRuntimeMode currentMode) {
        if (StringUtils.isNotBlank(confirmTaskId)) {
            ProtectedFieldBulkTask task = taskRepository.findByTaskId(confirmTaskId.trim());
            if (task == null) {
                throw new IllegalArgumentException("确认切换的任务不存在");
            }
            return deriveFromTask(task);
        }
        ProtectedFieldBulkTask latest = taskRepository.findLatestTask();
        if (latest == null) {
            return currentMode == ProtectionRuntimeMode.PROTECTED
                    ? ProtectionDataState.PROTECTED : ProtectionDataState.PLAIN;
        }
        ProtectionBulkTaskStatus status = ProtectionBulkTaskStatus.fromCode(latest.getStatus());
        if (!status.terminal()) {
            return ProtectionDataState.CONVERTING;
        }
        if (status != ProtectionBulkTaskStatus.COMPLETED) {
            // 失败、取消或需要回滚的最近任务不能声明范围已收敛。
            return ProtectionDataState.INVALID;
        }
        return targetState(ProtectionBulkOperationType.fromCode(latest.getOperationType()));
    }

    /**
     * 返回操作类型对应的目标数据状态。
     *
     * @param operationType 操作类型
     * @return 一键加密对应 {@code PROTECTED}，一键解密对应 {@code PLAIN}
     */
    public ProtectionDataState targetState(ProtectionBulkOperationType operationType) {
        return operationType == ProtectionBulkOperationType.ENCRYPT
                ? ProtectionDataState.PROTECTED : ProtectionDataState.PLAIN;
    }

    private ProtectionDataState deriveFromTask(ProtectedFieldBulkTask task) {
        List<ProtectedFieldBulkTaskField> fields = fieldRepository.listByTaskId(task.getTaskId());
        if (fields.isEmpty()) {
            return ProtectionDataState.INVALID;
        }
        for (ProtectedFieldBulkTaskField field : fields) {
            if (field.getDataState() != null
                    && ProtectionDataState.INVALID == ProtectionDataState.from(field.getDataState())) {
                return ProtectionDataState.INVALID;
            }
            if (!Boolean.TRUE.equals(field.getCompleted())) {
                return ProtectionDataState.CONVERTING;
            }
        }
        return targetState(ProtectionBulkOperationType.fromCode(task.getOperationType()));
    }
}
