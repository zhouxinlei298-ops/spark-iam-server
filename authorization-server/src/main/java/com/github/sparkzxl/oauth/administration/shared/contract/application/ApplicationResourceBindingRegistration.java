package com.github.sparkzxl.oauth.administration.shared.contract.application;

import lombok.Getter;

/**
 * <p>
 * 应用资源绑定登记命令；绑定必须命中已启用且可见的资源目录行
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
public final class ApplicationResourceBindingRegistration {

    private final String appId;
    private final String resourceIndicator;
    private final String audience;
    private final Boolean enabled;
    private final Long expectedVersion;

    /**
     * 创建绑定登记命令。
     *
     * @param appId             应用标识
     * @param resourceIndicator 已登记资源 URI
     * @param audience          显式受众；为空时等于资源 URI
     * @param enabled           是否启用；为空按启用处理
     * @param expectedVersion   更新时要求匹配的版本；新建时必须为空
     * @throws IllegalArgumentException 入参非法时抛出
     */
    public ApplicationResourceBindingRegistration(String appId, String resourceIndicator, String audience,
                                                  Boolean enabled, Long expectedVersion) {
        if (appId == null || appId.trim().isEmpty()) {
            throw new IllegalArgumentException("appId is required");
        }
        this.appId = appId.trim();
        this.resourceIndicator = ProtocolResourceUri.normalize(resourceIndicator);
        if (audience != null && (audience.trim().isEmpty() || !audience.equals(audience.trim())
                || audience.length() > 512)) {
            throw new IllegalArgumentException("Invalid audience");
        }
        this.audience = audience;
        this.enabled = enabled == null ? Boolean.TRUE : enabled;
        if (expectedVersion != null && expectedVersion < 1) {
            throw new IllegalArgumentException("expectedVersion must be positive when present");
        }
        this.expectedVersion = expectedVersion;
    }
}
