package com.github.sparkzxl.oauth.administration.principal.infrastructure.job;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.lock.LockInfo;
import com.github.sparkzxl.lock.LockTemplate;
import com.github.sparkzxl.lock.executor.LockExecutor;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 企业缓存任务必须区分分布式互斥锁与当天成功标记。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class EnterpriseCacheJobTest {

    @Mock
    private EnterpriseRepository enterpriseRepository;
    @Mock
    private RedisOps redisOps;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private SingleJvmLockTemplate lockTemplate;
    private EnterpriseCacheJob job;

    @BeforeEach
    void setUp() {
        lockTemplate = new SingleJvmLockTemplate();
        job = new EnterpriseCacheJob(enterpriseRepository, redisOps, lockTemplate);
        lenient().when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void successWritesIndependentFlagAndReleasesLock() {
        when(redisTemplate.hasKey(anyString())).thenReturn(false);
        when(enterpriseRepository.enterpriseCache()).thenReturn(true);

        job.enterpriseCache();

        verify(valueOperations).setIfAbsent(anyString(), eq("1"), eq(Duration.ofDays(1)));
        assertEquals(1, lockTemplate.releaseCount);
    }

    @Test
    void failureDoesNotWriteSuccessFlag() {
        when(redisTemplate.hasKey(anyString())).thenReturn(false);
        doThrow(new IllegalStateException("cache failed")).when(enterpriseRepository).enterpriseCache();

        assertThrows(IllegalStateException.class, () -> job.enterpriseCache());

        verify(valueOperations, never()).setIfAbsent(anyString(), anyString(), eq(Duration.ofDays(1)));
        assertEquals(1, lockTemplate.releaseCount);
    }

    @Test
    void existingSuccessFlagSkipsWorkAndLock() {
        when(redisTemplate.hasKey(anyString())).thenReturn(true);

        job.enterpriseCache();

        verify(enterpriseRepository, never()).enterpriseCache();
        assertEquals(0, lockTemplate.lockCount);
    }

    /**
     * SingleJvmLock模板。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class SingleJvmLockTemplate extends LockTemplate {
        private final ConcurrentMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();
        private int lockCount;
        private int releaseCount;

        /**
         * {@inheritDoc}
         */
        @Override
        public LockInfo lock(String key, long expire, long acquireTimeout, Class<? extends LockExecutor> executor) {
            ReentrantLock lock = locks.computeIfAbsent(key, ignored -> new ReentrantLock());
            lock.lock();
            lockCount++;
            return new LockInfo(Thread.currentThread().getId(), key, "test-lock", expire,
                    acquireTimeout, 1, new Object(), null);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean releaseLock(LockInfo lockInfo) {
            locks.get(lockInfo.getLockKey()).unlock();
            releaseCount++;
            return true;
        }
    }
}
