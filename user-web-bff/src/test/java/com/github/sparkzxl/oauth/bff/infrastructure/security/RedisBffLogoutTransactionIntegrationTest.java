package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.cache.redis.RedisOps;

import java.time.Duration;

import java.util.concurrent.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 使用显式指定的隔离 Redis 验证跨连接消费、TTL 和删除会话不能复活的不变量。
 *
 * @author zhouxinlei
 * @since 2026-10-09
 */
@EnabledIfSystemProperty(named = "logout.redis.port", matches = "[0-9]+")
class RedisBffLogoutTransactionIntegrationTest {
    @Test
    void twoIndependentNodesValidateBindingTtlAndAtomicReplay() throws Exception {
        LettuceConnectionFactory first = new LettuceConnectionFactory("127.0.0.1", Integer.getInteger("logout.redis.port"));
        LettuceConnectionFactory second = new LettuceConnectionFactory("127.0.0.1", Integer.getInteger("logout.redis.port"));
        first.afterPropertiesSet();
        second.afterPropertiesSet();
        try {
            RedisBffLogoutTransactionStore nodeA = store(first);
            RedisBffLogoutTransactionStore nodeB = store(second);
            String key = java.util.UUID.randomUUID().toString();
            nodeA.save(key, "browser", Duration.ofSeconds(5));
            assertThat(nodeB.consume(key, "wrong-browser")).isFalse();
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch gate = new CountDownLatch(1);
            try {
                Future<Boolean> a = pool.submit(() -> {
                    gate.await();
                    return nodeA.consume(key, "browser");
                });
                Future<Boolean> b = pool.submit(() -> {
                    gate.await();
                    return nodeB.consume(key, "browser");
                });
                gate.countDown();
                assertThat((a.get() ? 1 : 0) + (b.get() ? 1 : 0)).isEqualTo(1);
            } finally {
                pool.shutdownNow();
            }
            assertThat(nodeA.consume(key, "browser")).isFalse();
            nodeA.save(key, "browser", Duration.ofMillis(20));
            Thread.sleep(40);
            assertThat(nodeB.consume(key, "browser")).isFalse();
        } finally {
            first.destroy();
            second.destroy();
        }
    }

    @Test
    void deletedSessionCannotBeResurrectedByOtherNodeUpdate() {
        LettuceConnectionFactory factory = new LettuceConnectionFactory("127.0.0.1", Integer.getInteger("logout.redis.port"));
        factory.afterPropertiesSet();
        try {
            StringRedisTemplate template = new StringRedisTemplate(factory);
            RedisOps ops = mock(RedisOps.class);
            when(ops.getStringRedisTemplate()).thenReturn(template);
            when(ops.del(anyString())).thenAnswer(call -> Boolean.TRUE.equals(template.delete((String) call.getArgument(0))) ? 1L : 0L);
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper()
                    .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
            RedisBffSessionStore nodeA = new RedisBffSessionStore(ops, mapper, null);
            RedisBffSessionStore nodeB = new RedisBffSessionStore(ops, mapper, null);
            String id = java.util.UUID.randomUUID().toString();
            BffSession session = new BffSession(id, new com.github.sparkzxl.iam.core.user.AuthenticatedIdentity(
                    new com.github.sparkzxl.iam.core.user.IdentityPrincipal("subject", "alice", "Alice", null,
                            "tenant", java.util.Collections.emptyMap()), java.util.Collections.emptySet(), java.time.Instant.now(),
                    java.util.Collections.emptyMap()), "rp", "csrf", "access", "refresh", "Bearer",
                    java.time.Instant.now().plusSeconds(30), java.util.Collections.emptySet(),
                    java.time.Instant.now().plusSeconds(60), "tenant");
            nodeA.saveSession(session);
            assertThat(nodeB.updateSession(session.withSelectedTenantId("other-tenant"))).isTrue();
            nodeA.removeSession(id);
            assertThat(nodeB.updateSession(session)).isFalse();
            assertThat(nodeB.touchSession(id, java.time.Instant.now().plusSeconds(60))).isFalse();
            assertThat(nodeA.findSession(id)).isEmpty();
        } finally {
            factory.destroy();
        }
    }

    private RedisBffLogoutTransactionStore store(LettuceConnectionFactory factory) {
        StringRedisTemplate template = new StringRedisTemplate(factory);
        RedisOps ops = mock(RedisOps.class);
        when(ops.getStringRedisTemplate()).thenReturn(template);
        return new RedisBffLogoutTransactionStore(ops);
    }
}
