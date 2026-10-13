package org.apollo.oauth.iam.protocol.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.sso.IamSsoProperties;
import com.github.sparkzxl.iam.sso.SsoSessionPolicy;
import com.github.sparkzxl.iam.sso.SsoSessionPolicyResolver;
import com.github.sparkzxl.lock.LockInfo;
import com.github.sparkzxl.lock.LockTemplate;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.platform.domain.repository.TenantSsoPolicyRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantSsoPolicy;
import org.apollo.oauth.administration.shared.contract.sso.SsoPolicyCacheInvalidator;
import org.apollo.oauth.sharedkernel.oauth.LockKeyDefinition;
import org.apollo.oauth.administration.shared.infrastructure.config.ApolloDeploymentProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 按租户解析 SSO 会话生效策略。
 *
 * <p>策略优先读取 {@code tenant_sso_policy}；租户没有配置行时继承部署级 Nacos 基线。租户配置最终会被
 * 收敛到部署硬限制内，避免单个租户通过调大空闲或绝对超时来放宽安全边界。</p>
 *
 * <p>解析结果使用有界本地缓存：缓存条目按 LRU 限制数量，并在短时间内直接复用。缓存未命中时通过 Redis
 * 分布式锁限制同一租户的并发加载，避免多实例同时击穿策略数据源。数据源不可用时，优先返回仍未超出宽限期的
 * last-good 结果；没有任何可用缓存时抛出异常并保持 fail-closed，从而让
 * {@code DefaultSsoSessionService} 拒绝创建或复用 SSO 会话。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloSsoSessionPolicyResolver implements SsoSessionPolicyResolver, SsoPolicyCacheInvalidator {

    /**
     * 新鲜缓存与 last-good 缓存共同使用的最大条目数，避免本地缓存随租户数量无界增长。
     */
    private static final int MAX_CACHE_ENTRIES = 512;
    /**
     * 新鲜策略的缓存时长；超过该时间后必须重新访问策略数据源。
     */
    private static final Duration CACHE_TTL = Duration.ofSeconds(30);
    /**
     * 数据源故障时允许继续使用 last-good 结果的额外宽限时长。
     */
    private static final Duration STALE_GRACE = Duration.ofMinutes(2);
    /**
     * 分布式锁自动过期时间，防止持有线程异常退出后造成死锁。
     */
    private static final Duration LOCK_EXPIRE = Duration.ofSeconds(30);
    /**
     * 等待其他实例完成策略加载的最长时间；超时后只能使用有效本地缓存或 fail-closed。
     */
    private static final Duration LOCK_ACQUIRE_TIMEOUT = Duration.ofSeconds(3);

    private final TenantSsoPolicyRepository tenantSsoPolicyRepository;
    private final IamSsoProperties ssoProperties;
    private final ApolloDeploymentProperties deploymentProperties;
    private final LockTemplate lockTemplate;
    private final ObjectProvider<MeterRegistry> meterRegistryProvider;
    // 包内可见：测试可通过 withClock() 覆盖，保证时间相关逻辑可确定性验证。
    Clock clock = System::currentTimeMillis;

    // LRU 有界的新鲜缓存；last-good 缓存与其保存相同 Entry，专门用于数据源故障时的降级兜底。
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
     * ApolloSsoSessionPolicyResolver构造器。
     *
     * @param tenantSsoPolicyRepository 租户SSO策略Repository参数
     * @param ssoProperties             SSOProperties参数
     * @param lockTemplate              lock模板参数
     * @param meterRegistryProvider     meter注册表提供方参数
     */
    @Autowired
    public ApolloSsoSessionPolicyResolver(TenantSsoPolicyRepository tenantSsoPolicyRepository,
                                          IamSsoProperties ssoProperties,
                                          ApolloDeploymentProperties deploymentProperties,
                                          LockTemplate lockTemplate,
                                          ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.tenantSsoPolicyRepository = tenantSsoPolicyRepository;
        this.ssoProperties = ssoProperties;
        this.deploymentProperties = deploymentProperties;
        this.lockTemplate = lockTemplate;
        this.meterRegistryProvider = meterRegistryProvider;
    }

    /**
     * 覆盖内部时钟，供测试确定性控制当前时间。
     *
     * @param clock 测试注入的毫秒级时钟
     * @return 当前解析器，便于测试链式构造
     */
    ApolloSsoSessionPolicyResolver withClock(Clock clock) {
        this.clock = clock;
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SsoSessionPolicy resolve(AuthenticatedIdentity identity) {
        if (identity == null || identity.principal() == null) {
            throw new IllegalArgumentException("identity and principal must not be null");
        }
        String tenantId = identity.principal().tenantId();
        if (tenantId == null || tenantId.trim().isEmpty()) {
            throw new IllegalArgumentException("tenant id must not be blank");
        }
        long now = clock.currentTimeMillis();

        // 1. 快路径：新鲜缓存命中时直接返回，不访问策略数据源。
        Entry cached = readFresh(tenantId, now);
        if (cached != null) {
            incrementCounter("cache_hit");
            return cached.policy;
        }

        // 2. 分布式单飞：同一租户的并发未命中在多实例间共享一次数据源读取。
        String lockKey = LockKeyDefinition.SSO_SESSION_POLICY_RESOLVE_PREFIX + tenantId;
        LockInfo lockInfo;
        try {
            lockInfo = lockTemplate.lock(lockKey, LOCK_EXPIRE.toMillis(), LOCK_ACQUIRE_TIMEOUT.toMillis());
        } catch (RuntimeException failure) {
            return fallbackWhenLockUnavailable(tenantId, now, "lock_unavailable", failure);
        }
        if (lockInfo == null) {
            return fallbackWhenLockUnavailable(tenantId, now, "lock_timeout",
                    new IllegalStateException("timed out acquiring SSO policy lock"));
        }
        try {
            long lockedNow = clock.currentTimeMillis();
            Entry afterWait = readFresh(tenantId, lockedNow);
            if (afterWait != null) {
                incrementCounter("cache_hit_after_wait");
                return afterWait.policy;
            }
            SsoSessionPolicy resolved;
            try {
                resolved = resolveFromStore(tenantId);
            } catch (RuntimeException failure) {
                // 3. 数据源不可用时降级：宽限期内的 last-good 结果仍然可安全复用。
                Entry fallback = readStale(tenantId, lockedNow);
                if (fallback != null) {
                    incrementCounter("stale_fallback");
                    log.warn("SSO policy source unavailable for tenant [{}]; serving last-good cached policy",
                            tenantId, failure);
                    return fallback.policy;
                }
                // 4. 没有任何有效缓存时保持 fail-closed，不能静默放宽边界或复用未验证的策略。
                incrementCounter("fail_closed");
                log.error("SSO policy source unavailable for tenant [{}] and no valid cache; failing closed",
                        tenantId, failure);
                throw new IllegalStateException("SSO policy could not be resolved for tenant " + tenantId, failure);
            }
            writeCache(tenantId, resolved, lockedNow);
            incrementCounter("store_hit");
            return resolved;
        } finally {
            releaseQuietly(lockInfo);
        }
    }

    /**
     * 分布式锁不可用或等待超时时的安全出口：复用有效新鲜结果或宽限期内的 last-good 结果，否则 fail-closed。
     *
     * @param tenantId 租户 ID
     * @param now      当前毫秒时间戳
     * @param outcome  锁失败原因对应的可观测性结果
     * @param failure  锁等待或锁组件异常
     * @return 可安全使用的策略
     */
    private SsoSessionPolicy fallbackWhenLockUnavailable(String tenantId,
                                                         long now,
                                                         String outcome,
                                                         RuntimeException failure) {
        incrementCounter(outcome);
        Entry cached = readFresh(tenantId, now);
        if (cached != null) {
            incrementCounter("cache_hit_after_wait");
            return cached.policy;
        }
        Entry fallback = readStale(tenantId, now);
        if (fallback != null) {
            incrementCounter("stale_fallback");
            log.warn("SSO policy lock unavailable for tenant [{}]; serving last-good cached policy",
                    tenantId, failure);
            return fallback.policy;
        }
        incrementCounter("fail_closed");
        log.error("SSO policy lock unavailable for tenant [{}] and no valid cache; failing closed",
                tenantId, failure);
        throw new IllegalStateException("SSO policy could not be resolved for tenant " + tenantId, failure);
    }

    /**
     * 释放分布式锁；释放失败只记录告警，不把已经成功的策略解析改成失败。
     *
     * @param lockInfo 已获取的分布式锁信息
     */
    private void releaseQuietly(LockInfo lockInfo) {
        try {
            lockTemplate.releaseLock(lockInfo);
        } catch (RuntimeException failure) {
            log.warn("Failed to release SSO policy lock [{}]; it will expire automatically",
                    lockInfo.getLockKey(), failure);
        }
    }

    private SsoSessionPolicy resolveFromStore(String tenantId) {
        Optional<TenantSsoPolicy> row = tenantSsoPolicyRepository.findByTenantId(tenantId);
        // 没有租户专属配置时继承部署基线，并默认启用 SSO。
        return row.map(this::toPolicy).orElseGet(() -> baseline(true));
    }

    /**
     * 将租户策略行转换为框架会话策略，并把超时值收敛到硬限制内。
     *
     * @param row 数据库中的租户 SSO 策略行
     * @return 可供 SparkIAM 使用的会话策略
     */
    private SsoSessionPolicy toPolicy(TenantSsoPolicy row) {
        boolean enabled = row.getEnabled() == null || row.getEnabled();
        Duration idle = clampIdle(row.getIdleTimeoutSeconds());
        Duration max = clampLifetime(row.getMaxLifetimeSeconds());
        // 空闲超时不能超过绝对最大生命周期，否则会话可能越过绝对过期边界。
        if (idle.compareTo(max) > 0) {
            idle = max;
        }
        return new SsoSessionPolicy(idle, max, enabled);
    }

    /**
     * 构造部署级 Nacos 基线策略。
     *
     * @param enabled 是否启用 SSO 会话
     * @return 部署基线策略
     */
    private SsoSessionPolicy baseline(boolean enabled) {
        return new SsoSessionPolicy(ssoProperties.getIdleTimeout(), ssoProperties.getMaxLifetime(), enabled);
    }

    /**
     * 读取空闲超时并收敛到部署硬限制内；空值回落到部署基线。
     *
     * @param seconds 租户配置的空闲超时秒数，可为空
     * @return 收敛后的空闲超时
     */
    private Duration clampIdle(Integer seconds) {
        ApolloDeploymentProperties.HardLimits limits = deploymentProperties.getSso().getHardLimits();
        long value = seconds == null ? ssoProperties.getIdleTimeout().getSeconds() : seconds.longValue();
        long min = Math.max(1L, limits.getMinIdleTimeout().getSeconds());
        long max = limits.getMaxIdleTimeoutCeiling().getSeconds();
        if (value < min) {
            value = min;
        }
        if (value > max) {
            value = max;
        }
        return Duration.ofSeconds(value);
    }

    /**
     * 读取绝对最大生命周期并收敛到部署硬限制内；空值回落到部署基线。
     *
     * @param seconds 租户配置的绝对最大生命周期秒数，可为空
     * @return 收敛后的绝对最大生命周期
     */
    private Duration clampLifetime(Integer seconds) {
        ApolloDeploymentProperties.HardLimits limits = deploymentProperties.getSso().getHardLimits();
        long value = seconds == null ? ssoProperties.getMaxLifetime().getSeconds() : seconds.longValue();
        long max = limits.getMaxLifetimeCeiling().getSeconds();
        long min = Math.max(1L, limits.getMinIdleTimeout().getSeconds());
        if (value < min) {
            value = min;
        }
        if (value > max) {
            value = max;
        }
        return Duration.ofSeconds(value);
    }

    /**
     * 只读取仍处于新鲜期的缓存条目。
     *
     * @param tenantId 租户 ID
     * @param now      当前毫秒时间戳
     * @return 命中时返回缓存条目，否则返回 {@code null}
     */
    private Entry readFresh(String tenantId, long now) {
        synchronized (freshCache) {
            Entry entry = freshCache.get(tenantId);
            if (entry != null && entry.isFresh(now)) {
                return entry;
            }
            return null;
        }
    }

    /**
     * 只读取仍处于降级宽限期内的 last-good 条目。
     *
     * @param tenantId 租户 ID
     * @param now      当前毫秒时间戳
     * @return 可降级复用时返回条目，否则返回 {@code null}
     */
    private Entry readStale(String tenantId, long now) {
        synchronized (lastGood) {
            Entry entry = lastGood.get(tenantId);
            if (entry != null && entry.isWithinStaleWindow(now)) {
                return entry;
            }
            return null;
        }
    }

    /**
     * 将一次可信解析结果同时写入新鲜缓存和 last-good 缓存。
     *
     * @param tenantId 租户 ID
     * @param policy   已通过硬限制收敛的策略
     * @param now      解析完成时的毫秒时间戳
     */
    private void writeCache(String tenantId, SsoSessionPolicy policy, long now) {
        long freshUntil = now + CACHE_TTL.toMillis();
        long staleUntil = now + CACHE_TTL.toMillis() + STALE_GRACE.toMillis();
        Entry entry = new Entry(policy, freshUntil, staleUntil);
        synchronized (freshCache) {
            freshCache.put(tenantId, entry);
        }
        synchronized (lastGood) {
            lastGood.put(tenantId, entry);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void evict(String tenantId) {
        if (tenantId == null || tenantId.isEmpty()) {
            return;
        }
        // 策略变更后同时移除新鲜结果与降级兜底，确保下一次解析必须重新读取数据源。
        synchronized (freshCache) {
            freshCache.remove(tenantId);
        }
        synchronized (lastGood) {
            lastGood.remove(tenantId);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void evictAll() {
        // 全量失效用于策略批量变更或无法确定受影响租户的场景。
        synchronized (freshCache) {
            freshCache.clear();
        }
        synchronized (lastGood) {
            lastGood.clear();
        }
    }

    private void incrementCounter(String outcome) {
        if (meterRegistryProvider == null) {
            return;
        }
        MeterRegistry registry = meterRegistryProvider.getIfAvailable();
        if (registry == null) {
            return;
        }
        // MeterRegistry 缺失只表示可观测性不可用，不能影响安全策略解析主流程。
        Counter.builder("apollo.sso_policy.resolve")
                .tag("outcome", outcome)
                .register(registry)
                .increment();
    }

    /**
     * 内部使用的毫秒级时钟抽象，便于测试控制缓存过期与降级窗口。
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
        /**
         * 已完成硬限制收敛并可直接发布给会话服务的策略快照。
         */
        final SsoSessionPolicy policy;
        /**
         * 新鲜期结束时间；到达后不再作为正常命中返回。
         */
        final long freshUntilMillis;
        /**
         * last-good 降级期结束时间；到达后不允许继续兜底。
         */
        final long staleUntilMillis;

        /**
         * 创建缓存条目。
         *
         * @param policy           策略快照
         * @param freshUntilMillis 新鲜期结束时间（毫秒）
         * @param staleUntilMillis 降级期结束时间（毫秒）
         */
        Entry(SsoSessionPolicy policy, long freshUntilMillis, long staleUntilMillis) {
            this.policy = policy;
            this.freshUntilMillis = freshUntilMillis;
            this.staleUntilMillis = staleUntilMillis;
        }

        /**
         * 判断指定时间是否仍在新鲜期内。
         */
        boolean isFresh(long now) {
            return now < freshUntilMillis;
        }

        /**
         * 判断指定时间是否仍允许作为数据源故障时的 last-good 降级结果。
         */
        boolean isWithinStaleWindow(long now) {
            return now < staleUntilMillis;
        }
    }
}
