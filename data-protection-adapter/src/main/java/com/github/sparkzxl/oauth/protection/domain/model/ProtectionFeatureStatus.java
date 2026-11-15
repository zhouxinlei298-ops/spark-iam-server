package com.github.sparkzxl.oauth.protection.domain.model;

/**
 * 受保护字段治理能力状态。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public enum ProtectionFeatureStatus {

    /** 允许保护能力参与运行。 */
    ENABLED,

    /** 保护能力关闭，只允许直写运行。 */
    DISABLED;

    /**
     * 解析持久化状态文本。
     *
     * @param value 状态文本
     * @return 对应状态
     */
    public static ProtectionFeatureStatus from(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("protection feature status is required");
        }
        return valueOf(value.trim().toUpperCase());
    }
}
