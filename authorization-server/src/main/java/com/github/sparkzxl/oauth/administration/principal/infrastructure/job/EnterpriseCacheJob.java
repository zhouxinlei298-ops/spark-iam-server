package com.github.sparkzxl.oauth.administration.principal.infrastructure.job;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.lock.LockInfo;
import com.github.sparkzxl.lock.LockTemplate;
import java.time.Duration;
import java.time.LocalDate;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import com.github.sparkzxl.oauth.sharedkernel.oauth.LockKeyDefinition;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.EnterpriseCacheFlagKeyBuilder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 企业缓存定时任务。
 *
 * <p>分布式锁只负责多实例互斥；“当天已成功执行”由独立的成功标记表达。
 * 任务失败时不写成功标记，从而保留下一次调度的重试机会。</p>
 *
 * @author zhouxinlei
 * @since 2025-01-15 14:08:07
 */
@Slf4j
@Component
public class EnterpriseCacheJob {

    private static final EnterpriseCacheFlagKeyBuilder CACHE_KEY_BUILDER = new EnterpriseCacheFlagKeyBuilder();
    private static final Duration LOCK_EXPIRE = Duration.ofMinutes(30);
    private static final Duration LOCK_ACQUIRE_TIMEOUT = Duration.ZERO;
    private static final Duration SUCCESS_TTL = Duration.ofDays(1);

    private final EnterpriseRepository enterpriseRepository;
    private final RedisOps redisOps;
    private final LockTemplate lockTemplate;

    /**
     * EnterpriseCacheJob构造器。
     *
     * @param enterpriseRepository 企业Repository参数
     * @param redisOps             redisOps参数
     * @param lockTemplate         lock模板参数
     */
    public EnterpriseCacheJob(EnterpriseRepository enterpriseRepository,
                              RedisOps redisOps,
                              LockTemplate lockTemplate) {
        this.enterpriseRepository = enterpriseRepository;
        this.redisOps = redisOps;
        this.lockTemplate = lockTemplate;
    }

    /**
     * 企业缓存。
     *
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void enterpriseCache() {
        LocalDate today = LocalDate.now();
        CacheKey successKey = CACHE_KEY_BUILDER.key(today);
        if (Boolean.TRUE.equals(redisOps.getStringRedisTemplate().hasKey(successKey.getKey()))) {
            return;
        }

        String lockKey = LockKeyDefinition.ENTERPRISE_CACHE_FLAG_LOCK_PREFIX + today
                + LockKeyDefinition.ENTERPRISE_CACHE_FLAG_LOCK_SUFFIX;
        LockInfo lockInfo;
        try {
            lockInfo = lockTemplate.lock(lockKey, LOCK_EXPIRE.toMillis(), LOCK_ACQUIRE_TIMEOUT.toMillis());
        } catch (RuntimeException failure) {
            log.warn("Skip enterprise cache because distributed lock is unavailable: {}", lockKey, failure);
            return;
        }
        if (lockInfo == null) {
            log.info("Skip enterprise cache because another instance holds lock: {}", lockKey);
            return;
        }

        try {
            enterpriseRepository.enterpriseCache();
            redisOps.getStringRedisTemplate().opsForValue()
                    .setIfAbsent(successKey.getKey(), "1", SUCCESS_TTL);
        } finally {
            releaseQuietly(lockInfo);
        }
    }

    private void releaseQuietly(LockInfo lockInfo) {
        try {
            lockTemplate.releaseLock(lockInfo);
        } catch (RuntimeException failure) {
            log.warn("Failed to release enterprise cache lock [{}]; it will expire automatically",
                    lockInfo.getLockKey(), failure);
        }
    }
}
