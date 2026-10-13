package org.apollo.oauth.iam.protocol.infrastructure.security;

import com.github.sparkzxl.iam.server.token.ApplicationTokenPolicy;
import com.github.sparkzxl.iam.server.token.ApplicationTokenPolicyContext;
import com.github.sparkzxl.iam.server.token.ApplicationTokenPolicyResolver;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerProperties;
import com.github.sparkzxl.lock.LockInfo;
import com.github.sparkzxl.lock.LockTemplate;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.application.domain.repository.ApplicationTokenPolicyRepository;
import org.apollo.oauth.administration.shared.contract.token.TokenPolicyCacheInvalidator;
import org.apollo.oauth.sharedkernel.oauth.LockKeyDefinition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo应用令牌策略解析器。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloApplicationTokenPolicyResolver
        implements ApplicationTokenPolicyResolver, TokenPolicyCacheInvalidator {

    private static final int MAX_CACHE_ENTRIES = 512;
    private static final Duration CACHE_TTL = Duration.ofSeconds(30);
    private static final Duration STALE_GRACE = Duration.ofMinutes(2);
    private static final Duration LOCK_EXPIRE = Duration.ofSeconds(30);
    private static final Duration LOCK_ACQUIRE_TIMEOUT = Duration.ofSeconds(3);

    private final ApplicationTokenPolicyRepository tokenPolicyRepository;
    private final IamAuthorizationServerProperties serverProperties;
    private final LockTemplate lockTemplate;
    private final Clock clock;

    private final Map<String, Entry> freshCache = new LinkedHashMap<String, Entry>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
            return size() > MAX_CACHE_ENTRIES;
        }
    };
    private final Map<String, Entry> lastGood = new LinkedHashMap<String, Entry>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
            return size() > MAX_CACHE_ENTRIES;
        }
    };

    /**
     * ApolloApplicationTokenPolicyResolver构造器。
     *
     * @param tokenPolicyRepository 令牌策略Repository参数
     * @param serverProperties      serverProperties参数
     * @param lockTemplate          lock模板参数
     */
    public ApolloApplicationTokenPolicyResolver(ApplicationTokenPolicyRepository tokenPolicyRepository,
                                                IamAuthorizationServerProperties serverProperties,
                                                LockTemplate lockTemplate) {
        this.tokenPolicyRepository = tokenPolicyRepository;
        this.serverProperties = serverProperties;
        this.lockTemplate = lockTemplate;
        this.clock = System::currentTimeMillis;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationTokenPolicy resolve(ApplicationTokenPolicyContext context) {
        if (context == null) {
            throw new IllegalArgumentException("context must not be null");
        }
        String appId = context.appId();
        long now = clock.currentTimeMillis();

        Entry cached = readFresh(appId, now);
        if (cached != null) {
            return cached.policy;
        }

        String lockKey = LockKeyDefinition.TOKEN_POLICY_RESOLVE_PREFIX + appId;
        LockInfo lockInfo;
        try {
            lockInfo = lockTemplate.lock(lockKey, LOCK_EXPIRE.toMillis(), LOCK_ACQUIRE_TIMEOUT.toMillis());
        } catch (RuntimeException failure) {
            return fallbackWhenLockUnavailable(appId, now, failure);
        }
        if (lockInfo == null) {
            return fallbackWhenLockUnavailable(appId, now,
                    new IllegalStateException("timed out acquiring token policy lock"));
        }
        try {
            long lockedNow = clock.currentTimeMillis();
            Entry afterWait = readFresh(appId, lockedNow);
            if (afterWait != null) {
                return afterWait.policy;
            }
            ApplicationTokenPolicy resolved;
            try {
                resolved = resolveFromStore(appId);
            } catch (RuntimeException failure) {
                Entry fallback = readStale(appId, lockedNow);
                if (fallback != null) {
                    log.warn("Token policy source unavailable for app [{}]; serving last-good cached policy", appId, failure);
                    return fallback.policy;
                }
                log.error("Token policy source unavailable for app [{}] and no valid cache; failing closed", appId, failure);
                throw new IllegalStateException("Token policy could not be resolved for app " + appId, failure);
            }
            writeCache(appId, resolved, lockedNow);
            return resolved;
        } finally {
            releaseQuietly(lockInfo);
        }
    }

    private ApplicationTokenPolicy resolveFromStore(String appId) {
        Optional<org.apollo.oauth.administration.application.infrastructure.entity.ApplicationTokenPolicy> row = tokenPolicyRepository.findByAppId(appId);
        return row.map(this::mergeOverrides).orElseGet(this::baseline);
    }

    /**
     * 合并覆盖。
     *
     * @param row row参数
     * @return 处理结果
     */
    private ApplicationTokenPolicy mergeOverrides(org.apollo.oauth.administration.application.infrastructure.entity.ApplicationTokenPolicy row) {
        Duration access = row.getAccessTokenTtlOverride() != null
                ? Duration.ofSeconds(row.getAccessTokenTtlOverride())
                : serverProperties.accessTokenTtl();
        Duration refresh = row.getRefreshTokenTtlOverride() != null
                ? Duration.ofSeconds(row.getRefreshTokenTtlOverride())
                : serverProperties.refreshTokenTtl();
        Duration code = row.getAuthorizationCodeTtlOverride() != null
                ? Duration.ofSeconds(row.getAuthorizationCodeTtlOverride())
                : serverProperties.authorizationCodeTtl();
        Duration idToken = row.getIdTokenTtlOverride() != null
                ? Duration.ofSeconds(row.getIdTokenTtlOverride())
                : serverProperties.accessTokenTtl();
        return new ApplicationTokenPolicy(access, refresh, code, idToken);
    }

    private ApplicationTokenPolicy baseline() {
        return new ApplicationTokenPolicy(
                serverProperties.accessTokenTtl(),
                serverProperties.refreshTokenTtl(),
                serverProperties.authorizationCodeTtl(),
                serverProperties.accessTokenTtl());
    }

    private ApplicationTokenPolicy fallbackWhenLockUnavailable(String appId,
                                                               long now,
                                                               RuntimeException failure) {
        Entry cached = readFresh(appId, now);
        if (cached != null) {
            return cached.policy;
        }
        Entry fallback = readStale(appId, now);
        if (fallback != null) {
            log.warn("Token policy lock unavailable for app [{}]; serving last-good cached policy", appId, failure);
            return fallback.policy;
        }
        log.error("Token policy lock unavailable for app [{}] and no valid cache; failing closed", appId, failure);
        throw new IllegalStateException("Token policy could not be resolved for app " + appId, failure);
    }

    private void releaseQuietly(LockInfo lockInfo) {
        try {
            lockTemplate.releaseLock(lockInfo);
        } catch (RuntimeException failure) {
            log.warn("Failed to release token policy lock [{}]; it will expire automatically",
                    lockInfo.getLockKey(), failure);
        }
    }

    private Entry readFresh(String appId, long now) {
        synchronized (freshCache) {
            Entry entry = freshCache.get(appId);
            return entry != null && entry.isFresh(now) ? entry : null;
        }
    }

    private Entry readStale(String appId, long now) {
        synchronized (lastGood) {
            Entry entry = lastGood.get(appId);
            return entry != null && entry.isWithinStaleWindow(now) ? entry : null;
        }
    }

    private void writeCache(String appId, ApplicationTokenPolicy policy, long now) {
        long freshUntil = now + CACHE_TTL.toMillis();
        long staleUntil = now + CACHE_TTL.toMillis() + STALE_GRACE.toMillis();
        Entry entry = new Entry(policy, freshUntil, staleUntil);
        synchronized (freshCache) {
            freshCache.put(appId, entry);
        }
        synchronized (lastGood) {
            lastGood.put(appId, entry);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void evict(String appId) {
        if (appId == null || appId.isEmpty()) {
            return;
        }
        synchronized (freshCache) {
            freshCache.remove(appId);
        }
        synchronized (lastGood) {
            lastGood.remove(appId);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void evictAll() {
        synchronized (freshCache) {
            freshCache.clear();
        }
        synchronized (lastGood) {
            lastGood.clear();
        }
    }

    /**
     * 时钟。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @FunctionalInterface
    interface Clock {
        /**
         * 当前TimeMillis。
         *
         * @return 受影响行数
         */
        long currentTimeMillis();
    }

    /**
     * 条目。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    private static final class Entry {
        final ApplicationTokenPolicy policy;
        final long freshUntilMillis;
        final long staleUntilMillis;

        Entry(ApplicationTokenPolicy policy, long freshUntilMillis, long staleUntilMillis) {
            this.policy = policy;
            this.freshUntilMillis = freshUntilMillis;
            this.staleUntilMillis = staleUntilMillis;
        }

        boolean isFresh(long now) {
            return now < freshUntilMillis;
        }

        boolean isWithinStaleWindow(long now) {
            return now < staleUntilMillis;
        }
    }
}
