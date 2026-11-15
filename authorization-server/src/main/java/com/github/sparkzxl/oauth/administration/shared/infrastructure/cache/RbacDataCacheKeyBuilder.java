package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 用户 RBAC 数据缓存 key。
 *
 * @author zhouxinlei
 * @since 2026-09-02
 */
public class RbacDataCacheKeyBuilder implements CacheKeyBuilder {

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
        return CacheKeyDefinition.RBAC_DATA;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return Duration.ofDays(2);
    }
}
