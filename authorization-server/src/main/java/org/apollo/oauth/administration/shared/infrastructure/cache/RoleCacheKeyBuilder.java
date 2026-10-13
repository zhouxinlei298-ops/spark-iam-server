package org.apollo.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import org.apollo.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 角色缓存key
 *
 * @author zhouxinlei
 * @since 2024-04-18 11:25:23
 */
public class RoleCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * {@inheritDoc}
     */
    @NotNull
    @Override
    public String getPrefix() {
        return CacheKeyDefinition.ROLE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return Duration.ofHours(24);
    }
}
