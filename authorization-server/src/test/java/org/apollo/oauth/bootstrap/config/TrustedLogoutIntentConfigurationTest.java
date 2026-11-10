package org.apollo.oauth.bootstrap.config;

import com.github.sparkzxl.iam.redis.logout.RedisTrustedLogoutIntentStore;
import com.github.sparkzxl.iam.server.logout.InMemoryTrustedLogoutIntentStore;
import com.github.sparkzxl.iam.server.logout.TrustedLogoutIntentStore;
import com.github.sparkzxl.iam.server.logout.TrustedSsoSessionRevoker;
import com.github.sparkzxl.iam.spring.web.server.logout.TrustedLogoutIntentConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 意图存储/消费编排的装配条件：Redis 优先、无 Redis 内存兜底、缺 revoker 不创建 consumer。
  *
 * @author zhouxinlei
 * @since 2026-11-09
 */
class TrustedLogoutIntentConfigurationTest {

    private final TrustedLogoutIntentConfiguration configuration =
            new TrustedLogoutIntentConfiguration();

    @SuppressWarnings("unchecked")
    @Test
    void memoryStoreUsedWhenRedisIsAbsent() {
        ObjectProvider<StringRedisTemplate> redis = mock(ObjectProvider.class);
        when(redis.getIfAvailable()).thenReturn(null);

        TrustedLogoutIntentStore store = configuration.trustedLogoutIntentStore(redis);

        assertInstanceOf(InMemoryTrustedLogoutIntentStore.class, store);
    }

    @SuppressWarnings("unchecked")
    @Test
    void redisStoreUsedWhenRedisIsAvailable() {
        ObjectProvider<StringRedisTemplate> redis = mock(ObjectProvider.class);
        when(redis.getIfAvailable()).thenReturn(mock(StringRedisTemplate.class));

        TrustedLogoutIntentStore store = configuration.trustedLogoutIntentStore(redis);

        assertInstanceOf(RedisTrustedLogoutIntentStore.class, store);
    }

    @SuppressWarnings("unchecked")
    @Test
    void consumerCreatedOnlyWithRevoker() {
        InMemoryTrustedLogoutIntentStore store = new InMemoryTrustedLogoutIntentStore();
        ObjectProvider<com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener> listener =
                mock(ObjectProvider.class);
        when(listener.getIfAvailable()).thenReturn(null);
        ObjectProvider<TrustedSsoSessionRevoker> none = mock(ObjectProvider.class);
        when(none.getIfAvailable()).thenReturn(null);
        assertNull(configuration.trustedLogoutIntentConsumer(store, none, listener));

        ObjectProvider<TrustedSsoSessionRevoker> revoker = mock(ObjectProvider.class);
        when(revoker.getIfAvailable()).thenReturn((sessionId, generation) ->
                TrustedSsoSessionRevoker.RevocationResult.REVOKED);
        assertNotNull(configuration.trustedLogoutIntentConsumer(store, revoker, listener));
    }
}
