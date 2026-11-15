package com.github.sparkzxl.oauth.protection.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 保护运行模式快照状态矩阵测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
class ProtectionModeSnapshotMatrixTest {

    @Test
    void enabledAllowsAllRuntimeModesAtSnapshotLayer() {
        assertDoesNotThrow(() -> validate(ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.DIRECT));
        assertDoesNotThrow(() -> validate(ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.PROTECTED));
        assertDoesNotThrow(() -> validate(ProtectionFeatureStatus.ENABLED, ProtectionRuntimeMode.MIGRATION));
    }

    @Test
    void disabledAllowsOnlyDirectRuntimeMode() {
        assertDoesNotThrow(() -> validate(ProtectionFeatureStatus.DISABLED, ProtectionRuntimeMode.DIRECT));
        assertThrows(IllegalStateException.class,
                () -> validate(ProtectionFeatureStatus.DISABLED, ProtectionRuntimeMode.PROTECTED));
        assertThrows(IllegalStateException.class,
                () -> validate(ProtectionFeatureStatus.DISABLED, ProtectionRuntimeMode.MIGRATION));
    }

    private void validate(ProtectionFeatureStatus featureStatus, ProtectionRuntimeMode runtimeMode) {
        ProtectionModeSnapshot.validateMatrix(featureStatus, runtimeMode);
    }
}
