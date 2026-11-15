package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 租户资料缓存 key。
 *
 * <p>租户标识作为 key 的第二段显式传入，末尾段保证 key 至少三段，便于租户资料保存与租户注销按
 * {@code 前缀:租户:*} 即时清理。</p>
 *
 * <p>只缓存普通实体（与 {@code Application}、{@code ApplicationMfa} 同款），不缓存复合对象：
 * 框架 Redis 序列化对 final 类型不加最外层类型包装，复合对象读回会失败。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
public class TenantInfoDetailCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * 租户资料兜底 TTL。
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
        return CacheKeyDefinition.TENANT_INFO_DETAIL;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return FALLBACK_TTL;
    }
}
