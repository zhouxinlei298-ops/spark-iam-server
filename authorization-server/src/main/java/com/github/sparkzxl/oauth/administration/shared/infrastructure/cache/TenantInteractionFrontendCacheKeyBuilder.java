package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 租户交互页前端绑定缓存 key。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
public class TenantInteractionFrontendCacheKeyBuilder implements CacheKeyBuilder {

    private static final Duration FALLBACK_TTL = Duration.ofHours(12);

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
        return CacheKeyDefinition.TENANT_INTERACTION_FRONTEND;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return FALLBACK_TTL;
    }
}
