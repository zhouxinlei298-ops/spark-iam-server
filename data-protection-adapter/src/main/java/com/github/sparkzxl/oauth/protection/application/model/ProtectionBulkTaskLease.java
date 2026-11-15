package com.github.sparkzxl.oauth.protection.application.model;

import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkOperationType;

/**
 * 批量治理任务的执行租约。
 *
 * <p>租约由数据库条件更新产生，只保存任务 ID、任务租户、操作类型、执行实例和租约令牌；
 * 续期、释放和批次推进都必须携带同一实例与令牌，保证实例崩溃后只有租约过期的接管者能继续执行。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public class ProtectionBulkTaskLease {

    private final String taskId;
    private final String scopeId;
    private final ProtectionBulkOperationType operationType;
    private final String ownerInstance;
    private final String lockToken;

    /**
     * 创建任务租约。
     *
     * @param taskId        任务 ID
     * @param scopeId       任务租户范围
     * @param operationType 操作类型
     * @param ownerInstance 执行实例
     * @param lockToken     租约令牌
     */
    public ProtectionBulkTaskLease(String taskId, String scopeId, ProtectionBulkOperationType operationType,
                                   String ownerInstance, String lockToken) {
        if (isBlank(taskId) || isBlank(scopeId) || operationType == null
                || isBlank(ownerInstance) || isBlank(lockToken)) {
            throw new IllegalArgumentException("protection bulk task lease is incomplete");
        }
        this.taskId = taskId;
        this.scopeId = scopeId;
        this.operationType = operationType;
        this.ownerInstance = ownerInstance;
        this.lockToken = lockToken;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getScopeId() {
        return scopeId;
    }

    public ProtectionBulkOperationType getOperationType() {
        return operationType;
    }

    public String getOwnerInstance() {
        return ownerInstance;
    }

    public String getLockToken() {
        return lockToken;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
