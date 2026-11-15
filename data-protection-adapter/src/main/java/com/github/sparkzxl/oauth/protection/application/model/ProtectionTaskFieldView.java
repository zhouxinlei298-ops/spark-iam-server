package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 批量保护任务字段进度视图。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectionTaskFieldView {

    private final String ownerType;
    private final String fieldCode;
    private final String dataState;
    private final long totalCount;
    private final long processedCount;
    private final long successCount;
    private final long failureCount;
    private final long isolationCount;
    private final String failureReasonCode;
    private final Long cursorRecordId;
    private final boolean completed;
    private final int version;

    public ProtectionTaskFieldView(String ownerType, String fieldCode, String dataState, long totalCount,
                                   long processedCount, long successCount, long failureCount, long isolationCount,
                                   String failureReasonCode, Long cursorRecordId, boolean completed, int version) {
        this.ownerType = ownerType;
        this.fieldCode = fieldCode;
        this.dataState = dataState;
        this.totalCount = totalCount;
        this.processedCount = processedCount;
        this.successCount = successCount;
        this.failureCount = failureCount;
        this.isolationCount = isolationCount;
        this.failureReasonCode = failureReasonCode;
        this.cursorRecordId = cursorRecordId;
        this.completed = completed;
        this.version = version;
    }

    public String getOwnerType() {
        return ownerType;
    }

    public String getFieldCode() {
        return fieldCode;
    }

    public String getDataState() {
        return dataState;
    }

    public long getTotalCount() {
        return totalCount;
    }

    public long getProcessedCount() {
        return processedCount;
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

    public String getFailureReasonCode() {
        return failureReasonCode;
    }

    public Long getCursorRecordId() {
        return cursorRecordId;
    }

    public boolean isCompleted() {
        return completed;
    }

    public int getVersion() {
        return version;
    }
}
