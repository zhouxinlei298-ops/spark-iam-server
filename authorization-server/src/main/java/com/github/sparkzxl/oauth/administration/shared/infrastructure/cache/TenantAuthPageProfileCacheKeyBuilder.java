package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 租户认证页品牌配置行缓存 key。
 *
 * <p>与 {@code tenant_info} 同款：租户标识作为 key 第二段，末尾段保证至少三段，便于认证页配置写入
 * 与租户注销按 {@code 前缀:租户:*} 即时清理。只缓存普通实体（{@code TenantAuthPageProfile} 非 final），
 * 不缓存复合对象：框架 Redis 序列化对 final 类型不加最外层类型包装。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
public class TenantAuthPageProfileCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * 认证页配置兜底 TTL。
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
        return CacheKeyDefinition.TENANT_AUTH_PAGE_PROFILE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return FALLBACK_TTL;
    }
}
