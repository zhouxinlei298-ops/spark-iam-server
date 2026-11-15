package com.github.sparkzxl.oauth.protection.domain.model;

/**
 * 普通业务读写使用的保护运行模式。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public enum ProtectionRuntimeMode {

    /** 加密、索引、脱敏和投影全部启用的 fail-closed 模式。 */
    PROTECTED,

    /** 显式治理后的明文直读直写模式。 */
    DIRECT,

    /** 只允许受控迁移任务进入的中间模式。 */
    MIGRATION;

    /**
     * 解析持久化状态文本。
     *
     * @param value 状态文本
     * @return 对应模式
     */
    public static ProtectionRuntimeMode from(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("protection runtime mode is required");
        }
        return valueOf(value.trim().toUpperCase());
    }
}
