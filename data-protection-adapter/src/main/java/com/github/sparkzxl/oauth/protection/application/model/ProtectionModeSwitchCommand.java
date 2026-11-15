package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 运行模式受控切换命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectionModeSwitchCommand {

    private final long expectedVersion;
    private final String featureStatus;
    private final String runtimeMode;
    private final String confirmTaskId;
    private final String operationType;
    private final String reasonCode;
    private final String operatorId;
    private final String approvedBy;

    public ProtectionModeSwitchCommand(long expectedVersion, String featureStatus, String runtimeMode,
                                       String confirmTaskId, String operationType, String reasonCode,
                                       String operatorId, String approvedBy) {
        this.expectedVersion = expectedVersion;
        this.featureStatus = featureStatus;
        this.runtimeMode = runtimeMode;
        this.confirmTaskId = confirmTaskId;
        this.operationType = operationType;
        this.reasonCode = reasonCode;
        this.operatorId = operatorId;
        this.approvedBy = approvedBy;
    }

    public long getExpectedVersion() {
        return expectedVersion;
    }

    public String getFeatureStatus() {
        return featureStatus;
    }

    public String getRuntimeMode() {
        return runtimeMode;
    }

    public String getConfirmTaskId() {
        return confirmTaskId;
    }

    public String getOperationType() {
        return operationType;
    }

    public String getReasonCode() {
        return reasonCode;
    }

    public String getOperatorId() {
        return operatorId;
    }

    public String getApprovedBy() {
        return approvedBy;
    }
}
