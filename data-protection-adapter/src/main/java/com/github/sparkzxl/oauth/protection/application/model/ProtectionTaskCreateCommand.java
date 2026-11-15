package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 批量保护任务创建命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectionTaskCreateCommand {

    private final String tenantId;
    private final String operationType;
    private final String operatorId;
    private final String reasonCode;

    public ProtectionTaskCreateCommand(String tenantId, String operationType, String operatorId, String reasonCode) {
        this.tenantId = tenantId;
        this.operationType = operationType;
        this.operatorId = operatorId;
        this.reasonCode = reasonCode;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getOperationType() {
        return operationType;
    }

    public String getOperatorId() {
        return operatorId;
    }

    public String getReasonCode() {
        return reasonCode;
    }
}
