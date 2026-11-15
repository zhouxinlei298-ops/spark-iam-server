package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 租户当前启用登录策略缓存 key。
 *
 * <p>策略保存、租户注销都会按 {@code 前缀:租户:*} 即时清理；兜底 TTL 只用于带外改库场景。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
public class TenantLoginPolicyActiveCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * 登录策略兜底 TTL。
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
        return CacheKeyDefinition.TENANT_LOGIN_POLICY_ACTIVE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return FALLBACK_TTL;
    }
}
