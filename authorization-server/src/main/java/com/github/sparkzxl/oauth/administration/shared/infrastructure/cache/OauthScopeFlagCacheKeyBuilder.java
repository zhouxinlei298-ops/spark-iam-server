package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 全局 Scope 标志目录缓存 key。
 *
 * <p>全局目录不属于任何租户（管理端维护、变更极少），因此 key 不带租户段；失效由 Scope 目录写路径
 * 显式触发，兜底 TTL 只用于带外改库场景。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
public class OauthScopeFlagCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * 全局 Scope 标志兜底 TTL。
     */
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
        return CacheKeyDefinition.OAUTH_SCOPE_FLAG;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return FALLBACK_TTL;
    }
}
