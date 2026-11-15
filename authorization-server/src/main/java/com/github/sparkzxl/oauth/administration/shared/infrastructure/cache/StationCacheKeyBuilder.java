package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;

/**
 * 岗位缓存key
 *
 * @author zhouxinlei
 * @since 2024-04-18 11:25:23
 */
public class StationCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * {@inheritDoc}
     */
    @Override
    public String getPrefix() {
        return CacheKeyDefinition.STATION;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return Duration.ofHours(24);
    }
}
