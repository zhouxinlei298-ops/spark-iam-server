package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 应用 AppId 缓存 key 契约测试。
 *
 * <p>固定 v2 命名空间，避免读取实体包名迁移前的 Java 类型化缓存。</p>
 */
class ApplicationAppIdCacheKeyBuilderTest {

    @Test
    void keyUsesVersionedApplicationNamespace() {
        CacheKey key = new ApplicationAppIdCacheKeyBuilder().key("app-a");

        assertEquals(CacheKeyDefinition.APPLICATION_APP_ID + ":app-a", key.getKey());
        assertEquals("spark_authorization:application_app_id:v2:app-a", key.getKey());
    }
}
