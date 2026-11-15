package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 数据保护运行模式只读视图。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectionModeView {

    private final String scopeType;
    private final String scopeId;
    private final String featureStatus;
    private final String runtimeMode;
    private final String dataState;
    private final long modeVersion;

    public ProtectionModeView(String scopeType, String scopeId, String featureStatus, String runtimeMode,
                              String dataState, long modeVersion) {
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

    public String getFeatureStatus() {
        return featureStatus;
    }

    public String getRuntimeMode() {
        return runtimeMode;
    }

    public String getDataState() {
        return dataState;
    }

    public long getModeVersion() {
        return modeVersion;
    }
}
