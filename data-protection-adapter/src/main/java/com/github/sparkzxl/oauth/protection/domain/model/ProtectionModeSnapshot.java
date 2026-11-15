package com.github.sparkzxl.oauth.protection.domain.model;

/**
 * 不可变的运行模式快照。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class ProtectionModeSnapshot {

    private final String scopeType;
    private final String scopeId;
    private final ProtectionFeatureStatus featureStatus;
    private final ProtectionRuntimeMode runtimeMode;
    private final ProtectionDataState dataState;
    private final long modeVersion;

    /**
     * 创建运行模式快照。
     *
     * @param scopeType     治理范围类型
     * @param scopeId       治理范围标识
     * @param featureStatus 能力状态
     * @param runtimeMode   运行模式
     * @param dataState     数据状态摘要
     * @param modeVersion   模式版本
     */
    public ProtectionModeSnapshot(String scopeType, String scopeId, ProtectionFeatureStatus featureStatus,
                                  ProtectionRuntimeMode runtimeMode, ProtectionDataState dataState,
                                  long modeVersion) {
        if (scopeType == null || scopeType.trim().isEmpty() || scopeId == null || scopeId.trim().isEmpty()
                || featureStatus == null || runtimeMode == null || dataState == null || modeVersion < 0L) {
            throw new IllegalArgumentException("protection mode snapshot is invalid");
        }
        validateMatrix(featureStatus, runtimeMode);
        this.scopeType = scopeType;
        this.scopeId = scopeId;
        this.featureStatus = featureStatus;
        this.runtimeMode = runtimeMode;
        this.dataState = dataState;
        this.modeVersion = modeVersion;
    }

    public String getScopeType() {
        return scopeType;
    }

    public String getScopeId() {
        return scopeId;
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

    public long getModeVersion() {
        return modeVersion;
    }

    /**
     * 校验能力状态与运行模式组合。
     *
     * @param featureStatus 能力状态
     * @param runtimeMode   运行模式
     */
    public static void validateMatrix(ProtectionFeatureStatus featureStatus, ProtectionRuntimeMode runtimeMode) {
        if (featureStatus == ProtectionFeatureStatus.DISABLED && runtimeMode != ProtectionRuntimeMode.DIRECT) {
            throw new IllegalStateException("DISABLED protection feature only allows DIRECT runtime mode");
        }
    }
}
