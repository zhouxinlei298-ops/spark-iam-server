package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 字典项缓存key
 *
 * @author zhouxinlei
 * @since 2024-04-18 11:25:23
 */
public class DictCacheKeyBuilder implements CacheKeyBuilder {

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
        return CacheKeyDefinition.DICT;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return Duration.ofHours(24);
    }
}
