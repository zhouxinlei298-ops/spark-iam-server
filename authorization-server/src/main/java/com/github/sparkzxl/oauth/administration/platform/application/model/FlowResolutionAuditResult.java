package com.github.sparkzxl.oauth.administration.platform.application.model;

/**
 * Flow解析审计结果枚举。
 *
 * <p>数据库仍存储稳定的 value，展示文案由此枚举统一提供。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-08
 */
public enum FlowResolutionAuditResult {

    RESOLVED("RESOLVED", "解析成功"),
    NOT_FOUND("NOT_FOUND", "未找到"),
    UNAVAILABLE("UNAVAILABLE", "服务不可用"),
    DISABLED("DISABLED", "已禁用"),
    INVALID("INVALID", "配置无效");

    private final String value;
    private final String displayName;

    FlowResolutionAuditResult(String value, String displayName) {
        this.value = value;
        this.displayName = displayName;
    }

    public String value() {
        return value;
    }

    public String displayName() {
        return displayName;
    }

    public static FlowResolutionAuditResult fromValue(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Flow resolution audit result must not be blank");
        }
        for (FlowResolutionAuditResult result : values()) {
            if (result.value.equalsIgnoreCase(value.trim())) {
                return result;
            }
        }
        throw new IllegalArgumentException("Unknown Flow resolution audit result: " + value);
    }
}
