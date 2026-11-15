package com.github.sparkzxl.oauth.protection.application.model;

import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionFeatureStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionModeSnapshot;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionRuntimeMode;

/**
 * 显式运行模式初始化命令。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class ProtectionModeInitializationCommand {

    private final ProtectionFeatureStatus featureStatus;
    private final ProtectionRuntimeMode runtimeMode;
    private final ProtectionDataState dataState;

    /**
     * 创建初始化命令。
     *
     * @param featureStatus 能力状态
     * @param runtimeMode   运行模式
     * @param dataState     已由宿主推导的数据状态
     */
    public ProtectionModeInitializationCommand(ProtectionFeatureStatus featureStatus,
                                               ProtectionRuntimeMode runtimeMode,
                                               ProtectionDataState dataState) {
        if (featureStatus == null || runtimeMode == null || dataState == null) {
            throw new IllegalArgumentException("protection mode initialization state is required");
        }
        ProtectionModeSnapshot.validateMatrix(featureStatus, runtimeMode);
        this.featureStatus = featureStatus;
        this.runtimeMode = runtimeMode;
        this.dataState = dataState;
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
}
