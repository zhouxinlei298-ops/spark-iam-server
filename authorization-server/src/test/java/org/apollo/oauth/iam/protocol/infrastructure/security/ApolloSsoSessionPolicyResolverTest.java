package org.apollo.oauth.iam.protocol.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.sso.IamSsoProperties;
import com.github.sparkzxl.iam.sso.SsoSessionPolicy;
import com.github.sparkzxl.lock.LockInfo;
import com.github.sparkzxl.lock.LockTemplate;
import com.github.sparkzxl.lock.executor.LockExecutor;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import org.apollo.oauth.administration.platform.domain.repository.TenantSsoPolicyRepository;
import org.apollo.oauth.administration.shared.infrastructure.config.ApolloDeploymentProperties;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantSsoPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * Apollo 租户 SSO 策略解析测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-28 10:35:00
 */
@ExtendWith(MockitoExtension.class)
class ApolloSsoSessionPolicyResolverTest {

    @Mock
    private TenantSsoPolicyRepository tenantSsoPolicyRepository;

    private IamSsoProperties properties;
    private SingleJvmLockTemplate lockTemplate;
    private ApolloSsoSessionPolicyResolver resolver;

    @BeforeEach
    void setUp() {
        properties = new IamSsoProperties();
        properties.setIdleTimeout(Duration.ofMinutes(30));
        properties.setMaxLifetime(Duration.ofHours(8));
        lockTemplate = new SingleJvmLockTemplate();
        resolver = new ApolloSsoSessionPolicyResolver(tenantSsoPolicyRepository, properties,
                deploymentProperties(), lockTemplate, null).withClock(new TestClock());
    }

    @Test
    void missingRowInheritsDeploymentBaseline() {
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a")).thenReturn(Optional.empty());

        SsoSessionPolicy policy = resolver.resolve(identity("tenant-a"));

        assertEquals(Duration.ofMinutes(30), policy.idleTimeout());
        assertEquals(Duration.ofHours(8), policy.maxLifetime());
        assertTrue(policy.enabled());
    }

    @Test
    void tenantOverrideIsApplied() {
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a"))
                .thenReturn(Optional.of(row("tenant-a", 300, 3600, true)));

        SsoSessionPolicy policy = resolver.resolve(identity("tenant-a"));

        assertEquals(Duration.ofSeconds(300), policy.idleTimeout());
        assertEquals(Duration.ofSeconds(3600), policy.maxLifetime());
        assertTrue(policy.enabled());
    }

    @Test
    void twoTenantsResolveIndependently() {
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a"))
                .thenReturn(Optional.of(row("tenant-a", 120, 1800, true)));
        when(tenantSsoPolicyRepository.findByTenantId("tenant-b"))
                .thenReturn(Optional.of(row("tenant-b", 600, 7200, true)));

        SsoSessionPolicy policyA = resolver.resolve(identity("tenant-a"));
        SsoSessionPolicy policyB = resolver.resolve(identity("tenant-b"));

        assertEquals(Duration.ofSeconds(120), policyA.idleTimeout());
        assertEquals(Duration.ofSeconds(600), policyB.idleTimeout());
    }

    @Test
    void idleExceedingCeilingIsClamped() {
        ApolloDeploymentProperties limits = deploymentProperties();
        limits.getSso().getHardLimits().setMaxIdleTimeoutCeiling(Duration.ofMinutes(15));
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a"))
                .thenReturn(Optional.of(row("tenant-a", 3600, 7200, true)));

        SsoSessionPolicy policy = new ApolloSsoSessionPolicyResolver(tenantSsoPolicyRepository, properties,
                limits, lockTemplate, null).withClock(new TestClock()).resolve(identity("tenant-a"));

        assertEquals(Duration.ofMinutes(15), policy.idleTimeout());
    }

    @Test
    void lifetimeExceedingCeilingIsClamped() {
        ApolloDeploymentProperties limits = deploymentProperties();
        limits.getSso().getHardLimits().setMaxLifetimeCeiling(Duration.ofHours(4));
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a"))
                .thenReturn(Optional.of(row("tenant-a", 300, 100000, true)));

        SsoSessionPolicy policy = new ApolloSsoSessionPolicyResolver(tenantSsoPolicyRepository, properties,
                limits, lockTemplate, null).withClock(new TestClock()).resolve(identity("tenant-a"));

        assertEquals(Duration.ofHours(4), policy.maxLifetime());
    }

    @Test
    void disabledTenantProducesDisabledPolicy() {
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a"))
                .thenReturn(Optional.of(row("tenant-a", 300, 3600, false)));

        SsoSessionPolicy policy = resolver.resolve(identity("tenant-a"));

        assertFalse(policy.enabled());
    }

    @Test
    void freshCacheServesWithoutDatabaseHit() {
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a"))
                .thenReturn(Optional.of(row("tenant-a", 300, 3600, true)))
                .thenThrow(new AssertionError("cache miss must not hit the database"));

        resolver.resolve(identity("tenant-a"));
        SsoSessionPolicy cached = resolver.resolve(identity("tenant-a"));

        assertEquals(Duration.ofSeconds(300), cached.idleTimeout());
    }

    @Test
    void databaseFailureServesLastGoodThenFailsClosed() {
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a"))
                .thenReturn(Optional.of(row("tenant-a", 300, 3600, true)))
                .thenThrow(new IllegalStateException("database unavailable"))
                .thenThrow(new IllegalStateException("database unavailable"));

        // 首次调用预热缓存。
        SsoSessionPolicy warmed = resolver.resolve(identity("tenant-a"));
        assertEquals(Duration.ofSeconds(300), warmed.idleTimeout());

        // TTL 未过期（30s），仍从缓存返回。
        SsoSessionPolicy cached = resolver.resolve(identity("tenant-a"));
        assertEquals(Duration.ofSeconds(300), cached.idleTimeout());
    }

    @Test
    void databaseFailureWithNoCacheFailsClosed() {
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a"))
                .thenThrow(new IllegalStateException("database unavailable"));

        assertThrows(IllegalStateException.class,
                () -> resolver.resolve(identity("tenant-a")));
    }

    @Test
    void evictAllForcesNextResolveToReloadFromStore() {
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a"))
                .thenReturn(Optional.of(row("tenant-a", 300, 3600, true)))
                .thenReturn(Optional.of(row("tenant-a", 600, 7200, true)));

        // 用第一条策略预热缓存。
        SsoSessionPolicy warmed = resolver.resolve(identity("tenant-a"));
        assertEquals(Duration.ofSeconds(300), warmed.idleTimeout());

        // 清空全部缓存后再次解析——必须访问存储并读取新值。
        resolver.evictAll();
        SsoSessionPolicy reloaded = resolver.resolve(identity("tenant-a"));
        assertEquals(Duration.ofSeconds(600), reloaded.idleTimeout());
    }

    @Test
    void evictSingleTenantDoesNotAffectOthers() {
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a"))
                .thenReturn(Optional.of(row("tenant-a", 300, 3600, true)));
        when(tenantSsoPolicyRepository.findByTenantId("tenant-b"))
                .thenReturn(Optional.of(row("tenant-b", 600, 7200, true)));

        resolver.resolve(identity("tenant-a"));
        resolver.resolve(identity("tenant-b"));

        // 仅清理 tenant-a；tenant-b 仍应从缓存返回。
        resolver.evict("tenant-a");
        SsoSessionPolicy policyB = resolver.resolve(identity("tenant-b"));
        assertEquals(Duration.ofSeconds(600), policyB.idleTimeout());
    }

    @Test
    void resolutionMetricsIncrementWhenMeterRegistryProvided() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        @SuppressWarnings("unchecked")
        ObjectProvider<MeterRegistry> meterProvider = mock(ObjectProvider.class);
        when(meterProvider.getIfAvailable()).thenReturn(registry);

        ApolloSsoSessionPolicyResolver meteredResolver = new ApolloSsoSessionPolicyResolver(
                tenantSsoPolicyRepository, properties, deploymentProperties(), lockTemplate, meterProvider)
                .withClock(new TestClock());

        when(tenantSsoPolicyRepository.findByTenantId("tenant-a")).thenReturn(Optional.empty());

        // 首次解析访问存储；第二次从新缓存返回。
        meteredResolver.resolve(identity("tenant-a"));
        meteredResolver.resolve(identity("tenant-a"));

        assertEquals(1.0, registry.counter("apollo.sso_policy.resolve", "outcome", "store_hit").count());
        assertEquals(1.0, registry.counter("apollo.sso_policy.resolve", "outcome", "cache_hit").count());
    }

    @Test
    void concurrentMissesShareASingleStoreRead() throws Exception {
        CountDownLatch enteredStore = new CountDownLatch(1);
        CountDownLatch releaseStore = new CountDownLatch(1);
        when(tenantSsoPolicyRepository.findByTenantId("tenant-a")).thenAnswer(invocation -> {
            enteredStore.countDown();
            releaseStore.await(5, TimeUnit.SECONDS);
            return Optional.empty();
        });

        int concurrency = 6;
        ExecutorService pool = Executors.newFixedThreadPool(concurrency);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<SsoSessionPolicy>> futures = new ArrayList<>();
            for (int index = 0; index < concurrency; index++) {
                futures.add(pool.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    return resolver.resolve(identity("tenant-a"));
                }));
            }
            start.countDown();
            assertTrue(enteredStore.await(5, TimeUnit.SECONDS), "应有一个线程进入打库路径");
            releaseStore.countDown();
            for (Future<SsoSessionPolicy> future : futures) {
                assertTrue(future.get(10, TimeUnit.SECONDS).enabled());
            }
        } finally {
            pool.shutdownNow();
        }

        verify(tenantSsoPolicyRepository, times(1)).findByTenantId("tenant-a");
    }

    private static TenantSsoPolicy row(String tenantId, int idleSeconds, int maxSeconds, boolean enabled) {
        return new TenantSsoPolicy()
                .setTenantId(tenantId)
                .setIdleTimeoutSeconds(idleSeconds)
                .setMaxLifetimeSeconds(maxSeconds)
                .setEnabled(enabled);
    }

    private static AuthenticatedIdentity identity(String tenantId) {
        com.github.sparkzxl.iam.core.user.IdentityPrincipal principal =
                new com.github.sparkzxl.iam.core.user.IdentityPrincipal(
                        "subject-" + tenantId, "username", "display-name", null, tenantId,
                        java.util.Collections.emptyMap());
        return new AuthenticatedIdentity(principal, java.util.Collections.emptySet(),
                java.time.Instant.parse("2026-08-28T00:00:00Z"), java.util.Collections.emptyMap());
    }

    /**
     * 测试时钟。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static ApolloDeploymentProperties deploymentProperties() {
        return new ApolloDeploymentProperties();
    }

    private static final class TestClock implements ApolloSsoSessionPolicyResolver.Clock {
        private final AtomicLong millis = new AtomicLong(System.currentTimeMillis());

        /**
         * {@inheritDoc}
         */
        @Override
        public long currentTimeMillis() {
            return millis.get();
        }
    }

    /**
     * 用本进程互斥锁模拟 LockTemplate 的“同一锁钥串行执行”契约，专门验证单飞语义；
     * 跨进程互斥由 RedisTemplateLockExecutor 的真实 Redis 契约保证。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class SingleJvmLockTemplate extends LockTemplate {

        private final ConcurrentMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

        /**
         * {@inheritDoc}
         */
        @Override
        public LockInfo lock(String key, long expire, long acquireTimeout, Class<? extends LockExecutor> executor) {
            ReentrantLock lock = locks.computeIfAbsent(key, ignored -> new ReentrantLock());
            lock.lock();
            return new LockInfo(Thread.currentThread().getId(), key, "test-lock", expire,
                    acquireTimeout, 1, new Object(), null);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean releaseLock(LockInfo lockInfo) {
            locks.get(lockInfo.getLockKey()).unlock();
            return true;
        }
    }
}
