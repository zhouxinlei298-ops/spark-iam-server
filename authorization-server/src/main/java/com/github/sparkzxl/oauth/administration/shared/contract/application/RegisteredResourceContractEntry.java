package com.github.sparkzxl.oauth.administration.shared.contract.application;

import lombok.Getter;

/**
 * <p>
 * 客户端资源契约中的单个资源条目：准入绑定与展示名的合并只读投影。
 * </p>
 *
 * <p>准入事实（resourceIndicator / audience / version）与运行期 {@link ApplicationResourceBindingSnapshot}
 * 同源；displayName 来自资源目录行，仅供消费方展示，不参与运行期准入判定。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-28
 */
@Getter
public final class RegisteredResourceContractEntry {

    private final String resourceIndicator;
    private final String audience;
    private final String displayName;
    private final long version;

    /**
     * 创建契约条目。
     *
     * @param resourceIndicator 已登记的资源 URI
     * @param audience          显式受众；未单独配置时等于资源 URI
     * @param displayName       资源目录展示名；目录行缺失展示名时可为 {@code null}
     * @param version           绑定版本
     * @throws IllegalArgumentException 资源 URI 为空时抛出
     */
    public RegisteredResourceContractEntry(String resourceIndicator, String audience, String displayName,
                                           long version) {
        if (resourceIndicator == null || resourceIndicator.trim().isEmpty()) {
            throw new IllegalArgumentException("resource indicator is required");
        }
        this.resourceIndicator = resourceIndicator;
        this.audience = audience;
        this.displayName = displayName;
        this.version = version;
    }
}
