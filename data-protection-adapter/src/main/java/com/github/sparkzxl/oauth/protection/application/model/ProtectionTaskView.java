package com.github.sparkzxl.oauth.protection.application.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 批量保护任务视图。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectionTaskView {

    private final String taskId;
    private final String operationType;
    private final String operationDescription;
    private final String scopeType;
    private final String scopeId;
    private final String status;
    private final String statusDescription;
    private final String ownerInstance;
    private final long totalCount;
    private final long successCount;
    private final long failureCount;
    private final long isolationCount;
    private final LocalDateTime startedAt;
    private final LocalDateTime finishedAt;
    private final int version;
    private final List<ProtectionTaskFieldView> fields;

    public ProtectionTaskView(String taskId, String operationType, String operationDescription, String scopeType,
                              String scopeId, String status, String statusDescription, String ownerInstance,
                              long totalCount, long successCount, long failureCount, long isolationCount,
                              LocalDateTime startedAt, LocalDateTime finishedAt, int version,
                              List<ProtectionTaskFieldView> fields) {
        this.taskId = taskId;
        this.operationType = operationType;
        this.operationDescription = operationDescription;
        this.scopeType = scopeType;
        this.scopeId = scopeId;
        this.status = status;
        this.statusDescription = statusDescription;
        this.ownerInstance = ownerInstance;
        this.totalCount = totalCount;
        this.successCount = successCount;
        this.failureCount = failureCount;
        this.isolationCount = isolationCount;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.version = version;
        this.fields = Collections.unmodifiableList(new ArrayList<>(fields));
    }

    public String getTaskId() {
        return taskId;
    }

    public String getOperationType() {
        return operationType;
    }

    public String getOperationDescription() {
        return operationDescription;
    }

    public String getScopeType() {
        return scopeType;
    }

    public String getScopeId() {
        return scopeId;
    }

    public String getStatus() {
        return status;
    }

    public String getStatusDescription() {
        return statusDescription;
    }

    public String getOwnerInstance() {
        return ownerInstance;
    }

    public long getTotalCount() {
        return totalCount;
    }

    public long getSuccessCount() {
        return successCount;
    }

    public long getFailureCount() {
        return failureCount;
    }

    public long getIsolationCount() {
        return isolationCount;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public int getVersion() {
        return version;
    }

    public List<ProtectionTaskFieldView> getFields() {
        return fields;
    }
}
