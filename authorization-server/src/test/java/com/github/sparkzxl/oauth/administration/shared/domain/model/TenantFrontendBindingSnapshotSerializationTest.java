package com.github.sparkzxl.oauth.administration.shared.domain.model;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 租户交互前端绑定快照的缓存序列化约束测试。
 *
 * <p>落点解析会用 Redis 缓存该快照；一旦缺失可反序列化构造器，首次读库成功后所有请求都会
 * fail-closed。本测试固定「写入后能读回同一快照」这一约束。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-11
 */
class TenantFrontendBindingSnapshotSerializationTest {

    private final GenericJackson2JsonRedisSerializer serializer = new GenericJackson2JsonRedisSerializer();

    @Test
    void roundTripsThroughRedisJsonSerializer() {
        TenantFrontendBindingSnapshot snapshot = new TenantFrontendBindingSnapshot("tenant-a", "spark-user-web",
                TenantFrontendBindingStatus.PUBLISHED, 2, 4);

        TenantFrontendBindingSnapshot restored =
                serializer.deserialize(serializer.serialize(snapshot), TenantFrontendBindingSnapshot.class);

        assertNotNull(restored);
        assertEquals("tenant-a", restored.getTenantId());
        assertEquals("spark-user-web", restored.getFrontendAppId());
        assertEquals(TenantFrontendBindingStatus.PUBLISHED, restored.getStatus());
        assertEquals(2, restored.getPublishedVersion());
        assertEquals(4, restored.getVersion());
    }
}
