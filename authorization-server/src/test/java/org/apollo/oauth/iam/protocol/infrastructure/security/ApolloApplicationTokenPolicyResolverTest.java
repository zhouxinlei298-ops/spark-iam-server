package org.apollo.oauth.iam.protocol.infrastructure.security;

import com.github.sparkzxl.iam.server.token.ApplicationTokenPolicy;
import com.github.sparkzxl.iam.server.token.ApplicationTokenPolicyContext;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerProperties;
import com.github.sparkzxl.lock.LockInfo;
import com.github.sparkzxl.lock.LockTemplate;
import com.github.sparkzxl.lock.executor.LockExecutor;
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
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import org.apollo.oauth.administration.application.domain.repository.ApplicationTokenPolicyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Apollo应用令牌策略解析器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class ApolloApplicationTokenPolicyResolverTest {

    @Mock
    private ApplicationTokenPolicyRepository tokenPolicyRepository;

    private IamAuthorizationServerProperties serverProperties;
    private SingleJvmLockTemplate lockTemplate;
    private ApolloApplicationTokenPolicyResolver resolver;

    @BeforeEach
    void setUp() {
        serverProperties = new IamAuthorizationServerProperties();
        serverProperties.setAccessTokenTtl(Duration.ofHours(1));
        serverProperties.setRefreshTokenTtl(Duration.ofDays(30));
        serverProperties.setAuthorizationCodeTtl(Duration.ofMinutes(5));
        lockTemplate = new SingleJvmLockTemplate();
        resolver = new ApolloApplicationTokenPolicyResolver(tokenPolicyRepository, serverProperties, lockTemplate);
    }

    @Test
    void missingRowInheritsDeploymentBaseline() {
        when(tokenPolicyRepository.findByAppId("app-a")).thenReturn(Optional.empty());

        ApplicationTokenPolicy policy = resolver.resolve(new ApplicationTokenPolicyContext("app-a"));

        assertEquals(Duration.ofHours(1), policy.accessTokenTtl());
        assertEquals(Duration.ofDays(30), policy.refreshTokenTtl());
        assertEquals(Duration.ofMinutes(5), policy.authorizationCodeTtl());
    }

    @Test
    void perAppOverridesApplied() {
        when(tokenPolicyRepository.findByAppId("app-a"))
                .thenReturn(Optional.of(row("app-a", 1800, 86400, 120, 3600)));

        ApplicationTokenPolicy policy = resolver.resolve(new ApplicationTokenPolicyContext("app-a"));

        assertEquals(Duration.ofSeconds(1800), policy.accessTokenTtl());
        assertEquals(Duration.ofSeconds(86400), policy.refreshTokenTtl());
        assertEquals(Duration.ofSeconds(120), policy.authorizationCodeTtl());
        assertEquals(Duration.ofSeconds(3600), policy.idTokenTtl());
    }

    @Test
    void nullOverridesInheritBaseline() {
        when(tokenPolicyRepository.findByAppId("app-a"))
                .thenReturn(Optional.of(row("app-a", 1800, null, null, null)));

        ApplicationTokenPolicy policy = resolver.resolve(new ApplicationTokenPolicyContext("app-a"));

        assertEquals(Duration.ofSeconds(1800), policy.accessTokenTtl());
        assertEquals(Duration.ofDays(30), policy.refreshTokenTtl());
        assertEquals(Duration.ofMinutes(5), policy.authorizationCodeTtl());
    }

    @Test
    void twoAppsAreIndependent() {
        when(tokenPolicyRepository.findByAppId("app-a"))
                .thenReturn(Optional.of(row("app-a", 600, 7200, 60, 600)));
        when(tokenPolicyRepository.findByAppId("app-b"))
                .thenReturn(Optional.of(row("app-b", 3600, 172800, 300, 3600)));

        ApplicationTokenPolicy policyA = resolver.resolve(new ApplicationTokenPolicyContext("app-a"));
        ApplicationTokenPolicy policyB = resolver.resolve(new ApplicationTokenPolicyContext("app-b"));

        assertEquals(Duration.ofSeconds(600), policyA.accessTokenTtl());
        assertEquals(Duration.ofSeconds(3600), policyB.accessTokenTtl());
    }

    @Test
    void secondResolveServedFromCacheWithoutDbHit() {
        when(tokenPolicyRepository.findByAppId("app-a"))
                .thenReturn(Optional.of(row("app-a", 600, 7200, 60, 600)));

        resolver.resolve(new ApplicationTokenPolicyContext("app-a"));
        ApplicationTokenPolicy cached = resolver.resolve(new ApplicationTokenPolicyContext("app-a"));

        assertEquals(Duration.ofSeconds(600), cached.accessTokenTtl());
    }

    @Test
    void evictForcesDbReload() {
        when(tokenPolicyRepository.findByAppId("app-a"))
                .thenReturn(Optional.of(row("app-a", 600, 7200, 60, 600)))
                .thenReturn(Optional.of(row("app-a", 1200, 14400, 120, 1200)));

        ApplicationTokenPolicy first = resolver.resolve(new ApplicationTokenPolicyContext("app-a"));
        assertEquals(Duration.ofSeconds(600), first.accessTokenTtl());

        resolver.evictAll();
        ApplicationTokenPolicy reloaded = resolver.resolve(new ApplicationTokenPolicyContext("app-a"));
        assertEquals(Duration.ofSeconds(1200), reloaded.accessTokenTtl());
    }

    @Test
    void dbFailureWithCacheServesLastGood() {
        when(tokenPolicyRepository.findByAppId("app-a"))
                .thenReturn(Optional.of(row("app-a", 600, 7200, 60, 600)))
                .thenThrow(new RuntimeException("db down"));

        ApplicationTokenPolicy first = resolver.resolve(new ApplicationTokenPolicyContext("app-a"));
        // 第二次调用遇到数据库失败，但在陈旧窗口内仍返回缓存策略。
        ApplicationTokenPolicy fallback = resolver.resolve(new ApplicationTokenPolicyContext("app-a"));

        assertEquals(first, fallback);
    }

    @Test
    void dbFailureWithNoCacheFailsClosed() {
        when(tokenPolicyRepository.findByAppId("app-a"))
                .thenThrow(new RuntimeException("db down"));

        assertThrows(IllegalStateException.class,
                () -> resolver.resolve(new ApplicationTokenPolicyContext("app-a")));
    }

    @Test
    void concurrentMissesShareASingleStoreRead() throws Exception {
        CountDownLatch enteredStore = new CountDownLatch(1);
        CountDownLatch releaseStore = new CountDownLatch(1);
        when(tokenPolicyRepository.findByAppId("app-a")).thenAnswer(invocation -> {
            enteredStore.countDown();
            releaseStore.await(5, TimeUnit.SECONDS);
            return Optional.empty();
        });

        int concurrency = 6;
        ExecutorService pool = Executors.newFixedThreadPool(concurrency);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<ApplicationTokenPolicy>> futures = new ArrayList<>();
            for (int index = 0; index < concurrency; index++) {
                futures.add(pool.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    return resolver.resolve(new ApplicationTokenPolicyContext("app-a"));
                }));
            }
            start.countDown();
            assertTrue(enteredStore.await(5, TimeUnit.SECONDS), "应有一个线程进入打库路径");
            releaseStore.countDown();
            for (Future<ApplicationTokenPolicy> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        verify(tokenPolicyRepository, times(1)).findByAppId("app-a");
    }

    private static org.apollo.oauth.administration.application.infrastructure.entity.ApplicationTokenPolicy row(String appId, Integer access, Integer refresh,
                                                                                                                Integer code, Integer idToken) {
        return new org.apollo.oauth.administration.application.infrastructure.entity.ApplicationTokenPolicy()
                .setAppId(appId)
                .setAccessTokenTtlOverride(access)
                .setRefreshTokenTtlOverride(refresh)
                .setAuthorizationCodeTtlOverride(code)
                .setIdTokenTtlOverride(idToken);
    }

    /**
     * 测试时钟。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class TestClock implements ApolloApplicationTokenPolicyResolver.Clock {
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
     * 用本进程互斥锁模拟 LockTemplate 的“同一锁钥串行执行”契约，验证应用策略解析的单飞语义。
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
