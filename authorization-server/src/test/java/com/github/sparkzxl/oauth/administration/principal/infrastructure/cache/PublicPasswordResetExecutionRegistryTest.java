package com.github.sparkzxl.oauth.administration.principal.infrastructure.cache;

import com.github.sparkzxl.cache.redis.RedisOps;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import static com.github.sparkzxl.oauth.administration.principal.infrastructure.cache.PublicPasswordResetExecutionRegistry.Result.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/** 仅连接显式指定的本机隔离 Redis，验证登记转换，不清库。 */
@EnabledIfSystemProperty(named = "publicAccount.redisPort", matches = "[0-9]+")
class PublicPasswordResetExecutionRegistryTest {
    private LettuceConnectionFactory connectionFactory;
    private StringRedisTemplate redis;
    private PublicPasswordResetExecutionRegistry registry;
    private final List<String> keys = new ArrayList<>();

    @BeforeEach
    void setUp() {
        ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("io.lettuce.core"))
                .setLevel(ch.qos.logback.classic.Level.WARN);
        ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("org.springframework.data.redis"))
                .setLevel(ch.qos.logback.classic.Level.WARN);
        connectionFactory = new LettuceConnectionFactory("127.0.0.1",
                Integer.parseInt(System.getProperty("publicAccount.redisPort")));
        connectionFactory.afterPropertiesSet();
        redis = new StringRedisTemplate(connectionFactory);
        RedisOps redisOps = mock(RedisOps.class);
        when(redisOps.getStringRedisTemplate()).thenReturn(redis);
        registry = new PublicPasswordResetExecutionRegistry(redisOps);
    }

    @AfterEach
    void tearDown() {
        if (!keys.isEmpty()) {
            redis.delete(keys);
        }
        connectionFactory.destroy();
    }

    @Test
    void concurrentRegistrationHasOneOwnerWithoutExtendingExistingTtl() throws Exception {
        String flow = flow();
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Future<Optional<String>>> results = new ArrayList<>();
            for (int i = 0; i < 24; i++) {
                results.add(executor.submit(() -> registry.register("tenant-a", flow, 5000L)));
            }
            int owners = 0;
            for (Future<Optional<String>> result : results) {
                if (result.get(5, java.util.concurrent.TimeUnit.SECONDS).isPresent()) {
                    owners++;
                }
            }
            assertThat(owners).isEqualTo(1);
            long ttl = redis.getExpire(key("tenant-a", flow), java.util.concurrent.TimeUnit.MILLISECONDS);
            assertThat(registry.register("tenant-a", flow, 300000L)).isEmpty();
            assertThat(redis.getExpire(key("tenant-a", flow), java.util.concurrent.TimeUnit.MILLISECONDS))
                    .isPositive().isLessThanOrEqualTo(ttl);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void retryCooldownExpiresAndOldOwnerCannotReplaceNewRegistration() {
        String flow = flow();
        String first = registry.register("tenant-a", flow, 5000L).get();
        assertThat(registry.record("tenant-a", flow, first, RETRY, 2000L)).isTrue();
        assertThat(redis.opsForValue().get(key("tenant-a", flow))).isEqualTo("RETRY");
        assertThat(redis.getExpire(key("tenant-a", flow), java.util.concurrent.TimeUnit.MILLISECONDS))
                .isPositive().isLessThanOrEqualTo(2000L);
        assertThat(registry.register("tenant-a", flow, 5000L)).isEmpty();
        // 由服务器立即过期本测试键，模拟冷却到期，无进程时钟或等待假设。
        redis.expire(key("tenant-a", flow), Duration.ZERO);
        String second = registry.register("tenant-a", flow, 5000L).get();
        long ttl = redis.getExpire(key("tenant-a", flow), java.util.concurrent.TimeUnit.MILLISECONDS);
        assertThat(registry.record("tenant-a", flow, first, COMPLETED, 2000L)).isFalse();
        assertThat(registry.record("tenant-a", flow, first, RELEASE, 2000L)).isFalse();
        assertThat(redis.opsForValue().get(key("tenant-a", flow))).isEqualTo("PROCESSING:" + second);
        assertThat(redis.getExpire(key("tenant-a", flow), java.util.concurrent.TimeUnit.MILLISECONDS))
                .isPositive().isLessThanOrEqualTo(ttl);
    }

    @Test
    void terminalRegistrationIsOnlyTemporaryAndRedisLossAllowsRecovery() {
        for (PublicPasswordResetExecutionRegistry.Result terminal : new PublicPasswordResetExecutionRegistry.Result[]{COMPLETED, FAILED}) {
            String flow = flow();
            String owner = registry.register("tenant-a", flow, 5000L).get();
            assertThat(registry.record("tenant-a", flow, owner, terminal, 2000L)).isTrue();
            assertThat(redis.opsForValue().get(key("tenant-a", flow))).isEqualTo(terminal.name());
            assertThat(redis.getExpire(key("tenant-a", flow), java.util.concurrent.TimeUnit.MILLISECONDS))
                    .isPositive().isLessThanOrEqualTo(300000L);
            assertThat(registry.register("tenant-a", flow, 5000L)).isEmpty();
            redis.delete(key("tenant-a", flow));
            assertThat(registry.register("tenant-a", flow, 5000L)).isPresent();
        }
    }

    @Test
    void tenantIsolationAndOwnedReleaseDoNotDeleteAnotherRegistration() {
        String flow = flow();
        keys.add(key("tenant-b", flow));
        String ownerA = registry.register("tenant-a", flow, 5000L).get();
        String ownerB = registry.register("tenant-b", flow, 5000L).get();
        assertThat(registry.record("tenant-b", flow, ownerA, RELEASE, 2000L)).isFalse();
        assertThat(registry.record("tenant-a", flow, ownerA, RELEASE, 2000L)).isTrue();
        assertThat(registry.register("tenant-a", flow, 5000L)).isPresent();
        assertThat(redis.opsForValue().get(key("tenant-b", flow))).isEqualTo("PROCESSING:" + ownerB);
    }

    @Test
    void invalidKeysAndLimitsAreRejected() {
        String flow = flow();
        assertThatThrownBy(() -> registry.register("tenant:{other}", flow, 5000L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> registry.register("tenant-a", flow, 1L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> registry.record("tenant-a", flow, "invalid", RETRY, 2000L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(redis.hasKey(key("tenant-a", flow))).isFalse();
    }

    @Test
    void unknownScriptResultDoesNotGrantExecutionOrReportAcknowledgement() {
        RedisOps ops = mock(RedisOps.class);
        when(ops.getStringRedisTemplate()).thenReturn(mock(StringRedisTemplate.class));
        PublicPasswordResetExecutionRegistry unknown = new PublicPasswordResetExecutionRegistry(ops);
        String flow = flow();
        assertThatThrownBy(() -> unknown.register("tenant-a", flow, 5000L)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> unknown.record("tenant-a", flow, UUID.randomUUID().toString(), COMPLETED, 2000L))
                .isInstanceOf(IllegalStateException.class);
    }

    private String flow() {
        String flow = UUID.randomUUID().toString();
        keys.add(key("tenant-a", flow));
        return flow;
    }

    private String key(String tenant, String flow) {
        return CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "public-reset-execution:{" + tenant + ":" + flow + "}";
    }
}
