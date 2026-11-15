package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 企业缓存任务幂等标记 key。
 *
 * @author zhouxinlei
 * @since 2026-09-02
 */
public class EnterpriseCacheFlagKeyBuilder implements CacheKeyBuilder {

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
        return CacheKeyDefinition.ENTERPRISE_CACHE_FLAG;
    }
}
