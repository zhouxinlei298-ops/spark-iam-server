package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 租户PasskeyRP配置缓存 key。
 *
 * <p>租户标识作为 key 的第二段显式传入，便于租户注销与保存后按 {@code 前缀:租户:*} 清理。</p>
 *
 * <p>过期时间只是安全网：平台保存、运维体检 {@code apply}、租户注销都会即时失效，TTL 用于兜住
 * 「绕过应用直接改库」这类带外变更造成的陈旧读。空结果不写缓存，因此新配置不会被负缓存挡住。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-18
 */
public class TenantPasskeyRpConfigCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * 租户 RP 配置缓存兜底 TTL。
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
        return CacheKeyDefinition.TENANT_PASSKEY_RP_CONFIG;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return FALLBACK_TTL;
    }
}
