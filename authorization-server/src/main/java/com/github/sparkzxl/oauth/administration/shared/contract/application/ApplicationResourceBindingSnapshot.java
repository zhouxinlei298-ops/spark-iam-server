package com.github.sparkzxl.oauth.administration.shared.contract.application;

import lombok.Getter;

/**
 * <p>
 * 已校验的单资源受众绑定，不保存第二份 client policy
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
public final class ApplicationResourceBindingSnapshot {
    private final String resourceIndicator;
    private final String audience;
    private final long version;

    /**
     * 创建资源绑定。
     * @param resourceIndicator 已登记资源 URI
     * @param audience 显式受众；为空时等于资源 URI
     * @param version 绑定版本
     * @throws IllegalArgumentException URI、受众或版本非法时抛出
     */
    public ApplicationResourceBindingSnapshot(String resourceIndicator, String audience, long version) {
        this.resourceIndicator = ProtocolResourceUri.normalize(resourceIndicator);
        if (version < 1 || (audience != null && (audience.trim().isEmpty() || !audience.equals(audience.trim())
                || audience.length() > 512))) {
            throw new IllegalArgumentException("Invalid resource binding");
        }
        this.audience = audience == null ? this.resourceIndicator : audience;
        this.version = version;
    }
}
