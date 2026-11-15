package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 全局 Scope 目录缓存 key。
 *
 * <p>整目录共用一个 key（不带租户段）：同意页渲染、最小 ACR 查询与 scope 校验读的是同一份全局
 * 目录，按 scope 编码集合分别缓存会产生大量近似 key，且写后失效需要扫描。兜底 TTL 与其它全局目录
 * 一致，只用于兜住绕过应用直接改库的场景。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
public class OauthScopeDirectoryCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * 全局目录兜底 TTL。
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
        return CacheKeyDefinition.OAUTH_SCOPE_DIRECTORY;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return FALLBACK_TTL;
    }
}
