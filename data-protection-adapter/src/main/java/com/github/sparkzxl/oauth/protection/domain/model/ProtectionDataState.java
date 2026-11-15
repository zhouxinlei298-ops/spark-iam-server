package com.github.sparkzxl.oauth.protection.domain.model;

/**
 * 治理范围内的保护数据状态摘要。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public enum ProtectionDataState {

    /** 业务列仍为明文且没有活跃投影。 */
    PLAIN,

    /** 业务列已是密文且投影完整。 */
    PROTECTED,

    /** 转换任务运行中。 */
    CONVERTING,

    /** 同一范围内明文和密文并存。 */
    MIXED,

    /** 格式、投影或完整性校验失败。 */
    INVALID;

    /**
     * 解析持久化状态文本。
     *
     * @param value 状态文本
     * @return 对应数据状态
     */
    public static ProtectionDataState from(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("protection data state is required");
        }
        return valueOf(value.trim().toUpperCase());
    }
}
