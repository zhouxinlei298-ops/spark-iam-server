package org.apollo.oauth.bff.infrastructure.security;

import com.github.sparkzxl.cache.redis.RedisOps;

import java.time.Duration;
import java.util.Collections;

import org.apollo.oauth.bff.domain.port.BffLogoutTransactionStore;
import org.apollo.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * <p>
 * Redis 退出状态存储，原子校验浏览器绑定并消费状态
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @see BffLogoutTransactionStore
 * @since 2026-10-09
 */
public final class RedisBffLogoutTransactionStore implements BffLogoutTransactionStore {

    private static final String KEY_PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:logout:callback:";
    private static final DefaultRedisScript<Long> CONSUME = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end; "
                    + "return redis.call('DEL', KEYS[1])", Long.class);

    private final RedisOps redis;

    /**
     * 创建 Redis 退出状态存储。
     *
     * @param redis 提供字符串操作及 Lua 执行能力的 Redis 访问器
     */
    public RedisBffLogoutTransactionStore(RedisOps redis) {
        this.redis = redis;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(String state, String browserBinding, Duration ttl) {
        Boolean saved = redis.getStringRedisTemplate().opsForValue()
                .setIfAbsent(KEY_PREFIX + state, browserBinding, ttl);
        if (!Boolean.TRUE.equals(saved)) {
            throw new IllegalStateException("Logout transaction collision");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean consume(String state, String browserBinding) {
        Long consumed = redis.getStringRedisTemplate().execute(CONSUME,
                Collections.singletonList(KEY_PREFIX + state), browserBinding);
        return Long.valueOf(1).equals(consumed);
    }
}
