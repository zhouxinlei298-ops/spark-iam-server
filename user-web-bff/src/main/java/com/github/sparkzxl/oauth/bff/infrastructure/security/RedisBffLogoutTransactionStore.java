package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.cache.redis.RedisOps;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;

import com.github.sparkzxl.iam.bff.BffLogoutTransaction;
import com.github.sparkzxl.iam.bff.BffLogoutTransactionStore;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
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
public final class RedisBffLogoutTransactionStore implements com.github.sparkzxl.iam.bff.BffLogoutTransactionStore {

    private static final String KEY_PREFIX = OauthConstant.AUTHORIZATION_CACHE_PREFIX + "bff:logout:callback:";
    private static final DefaultRedisScript<String> CONSUME = new DefaultRedisScript<>(
            "local value=redis.call('GET',KEYS[1]); "
                    + "if not value then return false end; "
                    + "local separator=string.find(value,'|'); "
                    + "local binding=separator and string.sub(value,1,separator-1) or value; "
                    + "if binding ~= ARGV[1] then return false end; "
                    + "redis.call('DEL',KEYS[1]); return value", String.class);

    private final RedisOps redis;

    /**
     * 创建 Redis 退出状态存储。
     *
     * @param redis 提供字符串操作及 Lua 执行能力的 Redis 访问器
     */
    public RedisBffLogoutTransactionStore(RedisOps redis) {
        this.redis = redis;
    }

    /** 旧的二元字段入口，使用框架快照契约保存。 */
    public void save(String state, String browserBinding, Duration ttl) {
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            return;
        }
        Instant createdAt = Instant.now();
        saveIfAbsent(new BffLogoutTransaction(state, browserBinding, createdAt, createdAt.plus(ttl)), ttl);
    }

    @Override
    public void saveIfAbsent(BffLogoutTransaction transaction, Duration ttl) {
        if (transaction == null || ttl == null || ttl.isNegative() || ttl.isZero()
                || !transaction.isActive(Instant.now())) {
            throw new IllegalArgumentException("transaction and positive ttl are required");
        }
        Boolean saved = redis.getStringRedisTemplate().opsForValue()
                .setIfAbsent(KEY_PREFIX + transaction.state(), encode(transaction), ttl);
        if (!Boolean.TRUE.equals(saved)) {
            throw new IllegalStateException("Logout transaction collision");
        }
    }

    /** 旧的二元消费入口，成功时消费完整框架快照。 */
    public boolean consume(String state, String browserBinding) {
        return consume(state, browserBinding, Instant.now()).isPresent();
    }

    @Override
    public Optional<BffLogoutTransaction> consume(String state, String browserBinding, Instant now) {
        String value = redis.getStringRedisTemplate().execute(CONSUME,
                Collections.singletonList(KEY_PREFIX + state), browserBinding);
        if (value == null) {
            return Optional.empty();
        }
        return decode(state, value, now);
    }

    private static String encode(BffLogoutTransaction transaction) {
        return transaction.browserBindingHash() + "|" + transaction.createdAt().toEpochMilli()
                + "|" + transaction.expiresAt().toEpochMilli()
                + "|" + (transaction.displayTenant() == null ? "" : transaction.displayTenant());
    }

    private static Optional<BffLogoutTransaction> decode(String state, String value, Instant now) {
        String[] parts = value.split("\\|", -1);
        try {
            if (parts.length == 1) {
                return Optional.empty();
            }
            if (parts.length != 3 && parts.length != 4) {
                throw new IllegalArgumentException("invalid field count");
            }
            Instant createdAt = Instant.ofEpochMilli(Long.parseLong(parts[1]));
            Instant expiresAt = Instant.ofEpochMilli(Long.parseLong(parts[2]));
            if (!expiresAt.isAfter(now)) {
                return Optional.empty();
            }
            return Optional.of(new BffLogoutTransaction(state, parts[0], createdAt, expiresAt,
                    parts.length == 4 && !parts[3].isEmpty() ? parts[3] : null));
        } catch (RuntimeException failure) {
            throw new IllegalStateException("Corrupt BFF logout transaction", failure);
        }
    }
}
