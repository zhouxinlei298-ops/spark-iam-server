package com.github.sparkzxl.oauth.administration.shared.contract.application;

import lombok.Getter;

/**
 * <p>
 * 资源目录登记命令；URI 在此规范化，非法登记直接拒绝
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
public final class ApiResourceRegistration {

    /**
     * 资源范围：租户私有。
     */
    public static final String SCOPE_TENANT = "TENANT";
    /**
     * 资源范围：平台共享。
     */
    public static final String SCOPE_PLATFORM = "PLATFORM";

    private final String resourceIndicator;
    private final String displayName;
    private final String resourceType;
    private final String resourceScope;
    private final String defaultAudience;
    private final Boolean enabled;
    private final Long expectedVersion;

    /**
     * 创建资源登记命令。
     *
     * @param resourceIndicator 资源 URI（必须已规范化）
     * @param displayName       展示名，可为空
     * @param resourceType      业务类型，可为空
     * @param resourceScope     TENANT 或 PLATFORM
     * @param defaultAudience   管理面默认受众建议，可为空
     * @param enabled           是否启用；为空按启用处理
     * @param expectedVersion   更新时要求匹配的版本；新建时必须为空
     * @throws IllegalArgumentException 入参非法时抛出
     */
    public ApiResourceRegistration(String resourceIndicator, String displayName, String resourceType,
                                   String resourceScope, String defaultAudience, Boolean enabled,
                                   Long expectedVersion) {
        this.resourceIndicator = ProtocolResourceUri.normalize(resourceIndicator);
        this.displayName = trimToNull(displayName, 128, "displayName");
        this.resourceType = trimToNull(resourceType, 64, "resourceType");
        this.resourceScope = normalizeScope(resourceScope);
        this.defaultAudience = trimToNull(defaultAudience, 512, "defaultAudience");
        this.enabled = enabled == null ? Boolean.TRUE : enabled;
        if (expectedVersion != null && expectedVersion < 1) {
            throw new IllegalArgumentException("expectedVersion must be positive when present");
        }
        this.expectedVersion = expectedVersion;
    }

    private static String normalizeScope(String scope) {
        String value = scope == null ? SCOPE_TENANT : scope.trim().toUpperCase(java.util.Locale.ROOT);
        if (!SCOPE_TENANT.equals(value) && !SCOPE_PLATFORM.equals(value)) {
            throw new IllegalArgumentException("resourceScope must be TENANT or PLATFORM");
        }
        return value;
    }

    private static String trimToNull(String value, int maxLength, String name) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(name + " is too long");
        }
        return trimmed;
    }
}
