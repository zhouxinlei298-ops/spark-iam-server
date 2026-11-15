package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 应用 AppId 缓存 key。
 *
 * @author zhouxinlei
 * @since 2026-09-02
 */
public class ApplicationAppIdCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * {@inheritDoc}
     */
    @NotNull
    @Override
    public String getTenant() {
        return "";
    }

    /**
     * {@inheritDoc}
     */
    @NotNull
    @Override
    public String getPrefix() {
        return CacheKeyDefinition.APPLICATION_APP_ID;
    }
}
