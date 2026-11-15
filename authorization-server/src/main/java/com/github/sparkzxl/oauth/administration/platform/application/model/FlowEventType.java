package com.github.sparkzxl.oauth.administration.platform.application.model;

/**
 * Flow 领域事件类型枚举。
 *
 * <p>实体层 {@code FlowEventOutbox.eventType} 保持 String 列存储，
 * 业务逻辑层通过此枚举收口所有事件类型，避免魔法字符串。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
public enum FlowEventType {

    /**
     * 平台默认 Flow 发布
     */
    PLATFORM_FLOW_PUBLISHED("PlatformFlowPublishedEvent"),

    /**
     * 平台默认 Flow 版本退役
     */
    PLATFORM_FLOW_RETIRED("PlatformFlowRetiredEvent"),

    /**
     * 租户自定义 Flow 发布
     */
    TENANT_FLOW_PUBLISHED("TenantFlowPublishedEvent"),

    /**
     * 租户选择状态变更（发布切 CUSTOM / 恢复默认切 INHERIT_DEFAULT）
     */
    TENANT_FLOW_SELECTION_CHANGED("TenantFlowSelectionChangedEvent"),

    /**
     * 客户端级 Flow 选择变更
     */
    CLIENT_FLOW_SELECTION_CHANGED("ClientFlowSelectionChangedEvent");

    private final String value;

    FlowEventType(String value) {
        this.value = value;
    }

    /**
     * 数据库存储值（事件名称）。
     */
    public String value() {
        return value;
    }

    /**
     * 从数据库字符串解析，忽略大小写和下划线差异。
     *
     * @param value 事件名称
     * @return 匹配的枚举
     * @throws IllegalArgumentException 未知值时抛出
     */
    public static FlowEventType fromValue(String value) {
        if (value == null) {
            throw new IllegalArgumentException("FlowEventType value must not be null");
        }
        for (FlowEventType type : values()) {
            if (type.value.equalsIgnoreCase(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown FlowEventType value: " + value);
    }
}
