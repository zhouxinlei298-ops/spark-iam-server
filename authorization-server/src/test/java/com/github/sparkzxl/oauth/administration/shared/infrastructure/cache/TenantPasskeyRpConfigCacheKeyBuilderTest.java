package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * <p>
 * 租户 Passkey RP 配置缓存 key 契约测试
 * </p>
 * <p>
 * 固定 key 形状（{@code 前缀:租户:客户端}，与保存/租户注销的按租户前缀清理一致）与兜底 TTL：
 * 带外改库造成的陈旧读必须有上界，不能只依赖应用侧失效。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
class TenantPasskeyRpConfigCacheKeyBuilderTest {

    @Test
    void keyIsTenantScopedAndCarriesAFallbackTtl() {
        CacheKey key = new TenantPasskeyRpConfigCacheKeyBuilder().key("tenant-a", "master");

        assertEquals(CacheKeyDefinition.TENANT_PASSKEY_RP_CONFIG + ":tenant-a:master", key.getKey());
        assertNotNull(key.getExpire());
        assertEquals(Duration.ofHours(12), key.getExpire());
    }
}
