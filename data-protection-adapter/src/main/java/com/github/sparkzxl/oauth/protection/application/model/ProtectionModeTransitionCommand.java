package com.github.sparkzxl.oauth.protection.application.model;

import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionFeatureStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionModeSnapshot;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionRuntimeMode;

/**
 * 运行模式受控切换命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class ProtectionModeTransitionCommand {

    private final ProtectionFeatureStatus featureStatus;
    private final ProtectionRuntimeMode runtimeMode;
    private final ProtectionDataState dataState;
    private final String operationType;
    private final String reasonCode;
    private final String operatorId;
    private final String approvedBy;
    private final String resultCode;

    /**
     * 创建切换命令。
     *
     * @param featureStatus 目标能力状态
     * @param runtimeMode   目标运行模式
     * @param dataState     切换前数据状态摘要
     * @param operationType 运营操作类型
     * @param reasonCode    原因码
     * @param operatorId    操作者
     * @param approvedBy    审批人
     * @param resultCode    结果码
     */
    public ProtectionModeTransitionCommand(ProtectionFeatureStatus featureStatus,
                                           ProtectionRuntimeMode runtimeMode,
                                           ProtectionDataState dataState,
                                           String operationType,
                                           String reasonCode,
                                           String operatorId,
                                           String approvedBy,
                                           String resultCode) {
        if (featureStatus == null || runtimeMode == null || dataState == null
                || isBlank(operationType) || isBlank(reasonCode) || isBlank(operatorId)) {
            throw new IllegalArgumentException("protection mode transition command is incomplete");
        }
        ProtectionModeSnapshot.validateMatrix(featureStatus, runtimeMode);
        this.featureStatus = featureStatus;
        this.runtimeMode = runtimeMode;
        this.dataState = dataState;
        this.operationType = operationType.trim();
        this.reasonCode = reasonCode.trim();
        this.operatorId = operatorId.trim();
        this.approvedBy = approvedBy;
        this.resultCode = isBlank(resultCode) ? "SWITCHED" : resultCode.trim();
    }

    public ProtectionFeatureStatus getFeatureStatus() {
        return featureStatus;
    }

    public ProtectionRuntimeMode getRuntimeMode() {
        return runtimeMode;
    }

    public ProtectionDataState getDataState() {
        return dataState;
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

    public String getResultCode() {
        return resultCode;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
