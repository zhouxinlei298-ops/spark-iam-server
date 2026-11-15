package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

import com.github.sparkzxl.cache.redis.RedisOps;
import java.util.Collections;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * <p>
 * 基于 Redis 固定窗口的跨客户端内省限流器。
 * </p>
 *
 * <p>键只包含已验证的调用方 client id（不是令牌、不是凭据），单次 INCR + PEXPIRE 原子完成。
 * Redis 异常时返回 {@code false}，由调用方按 RFC 7662 §2.2 返回 {@code active=false}，
 * 不会因限流组件故障放宽范围。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
public class RedisApolloIntrospectionRateLimiter implements ApolloIntrospectionRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisApolloIntrospectionRateLimiter.class);

    private static final String RATE_KEY_PREFIX = "introspection-cross-client-rate:";

    private static final DefaultRedisScript<Long> INCREMENT = new DefaultRedisScript<>(
            "local count = redis.call('INCR', KEYS[1]); "
                    + "if count == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]); end; "
                    + "return count;", Long.class);

    private final RedisOps redisOps;
    private final ApolloIntrospectionScopeProperties properties;

    /**
     * 创建 Redis 固定窗口限流器
     *
     * @param redisOps   Redis 操作组件
     * @param properties 内省范围配置（提供上限与窗口）
     */
    public RedisApolloIntrospectionRateLimiter(RedisOps redisOps, ApolloIntrospectionScopeProperties properties) {
        this.redisOps = redisOps;
        this.properties = properties;
    }

    @Override
    public boolean allow(String callerClientId) {
        int limit = properties.getCrossClientRateLimit();
        if (StringUtils.isBlank(callerClientId) || limit <= 0 || properties.getCrossClientRateWindow() == null
                || properties.getCrossClientRateWindow().isZero()
                || properties.getCrossClientRateWindow().isNegative()) {
            return false;
        }
        String key = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + RATE_KEY_PREFIX + callerClientId;
        try {
            Long count = redisOps.getStringRedisTemplate().execute(INCREMENT, Collections.singletonList(key),
                    String.valueOf(properties.getCrossClientRateWindow().toMillis()));
            return count <= limit;
        } catch (RuntimeException exception) {
            log.warn("Cross-client introspection rate limiter unavailable (fail-closed): caller={}",
                    callerClientId, exception);
            return false;
        }
    }

    @Override
    public ApolloIntrospectionRateLimitDecision check(String callerClientId) {
        int limit = properties.getCrossClientRateLimit();
        if (StringUtils.isBlank(callerClientId) || limit <= 0 || properties.getCrossClientRateWindow() == null
                || properties.getCrossClientRateWindow().isZero()
                || properties.getCrossClientRateWindow().isNegative()) {
            return ApolloIntrospectionRateLimitDecision.unavailableDecision();
        }
        String key = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + RATE_KEY_PREFIX + callerClientId;
        try {
            Long count = redisOps.getStringRedisTemplate().execute(INCREMENT,
                    Collections.singletonList(key),
                    String.valueOf(properties.getCrossClientRateWindow().toMillis()));
            return count <= limit ? ApolloIntrospectionRateLimitDecision.allow()
                    : ApolloIntrospectionRateLimitDecision.rateLimited();
        } catch (RuntimeException exception) {
            log.warn("Cross-client introspection rate limiter unavailable (fail-closed): caller={}",
                    callerClientId, exception);
            return ApolloIntrospectionRateLimitDecision.unavailableDecision();
        }
    }
}
