package com.github.sparkzxl.oauth.iam.authorization.infrastructure.social;

import com.github.sparkzxl.cache.redis.RedisOps;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.Collections;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.SocialInteractionStateIndex;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * <p>
 * 基于 Redis 的社交 state 索引（多节点共享）。
 * </p>
 *
 * <p>key 使用 state 的 SHA-256 摘要，不落原始 state 明文；消费由 Lua 在 Redis 内原子完成
 * （GET+DEL），保证同一 state 在跨节点并发回调下最多被一个节点消费。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23
 */
public class RedisSocialInteractionStateIndex implements SocialInteractionStateIndex {

    private static final String PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "social-state:";

    private static final DefaultRedisScript<String> GET_AND_DELETE = new DefaultRedisScript<>(
            "local value=redis.call('GET',KEYS[1]); "
                    + "if value==false then return nil end; "
                    + "redis.call('DEL',KEYS[1]); return value",
            String.class);

    private final RedisOps redisOps;

    /**
     * 创建 Redis 社交 state 索引
     *
     * @param redisOps Redis 操作入口
     */
    public RedisSocialInteractionStateIndex(RedisOps redisOps) {
        if (redisOps == null) {
            throw new IllegalArgumentException("redisOps must not be null");
        }
        this.redisOps = redisOps;
    }

    /**
     * 保存 state 与授权交互的绑定
     *
     * @param state         框架生成的 state
     * @param interactionId 授权交互标识
     * @param timeToLive    绑定存活时间
     */
    @Override
    public void save(String state, String interactionId, Duration timeToLive) {
        if (StringUtils.isBlank(state) || StringUtils.isBlank(interactionId)) {
            throw new IllegalArgumentException("state and interactionId must not be blank");
        }
        Duration ttl = timeToLive == null || timeToLive.isZero() || timeToLive.isNegative()
                ? Duration.ofMinutes(5) : timeToLive;
        redisOps.getStringRedisTemplate().opsForValue().set(key(state), interactionId, ttl);
    }

    /**
     * 原子消费 state 对应的授权交互标识
     *
     * @param state 框架生成的 state
     * @return 匹配且未过期的 interactionId
     */
    @Override
    public Optional<String> consume(String state) {
        if (StringUtils.isBlank(state)) {
            return Optional.empty();
        }
        String interactionId = redisOps.getStringRedisTemplate().execute(GET_AND_DELETE,
                Collections.singletonList(key(state)));
        return StringUtils.isBlank(interactionId) ? Optional.empty() : Optional.of(interactionId);
    }

    private String key(String state) {
        return PREFIX + digest(state);
    }

    private static String digest(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required for social interaction state index", exception);
        }
    }
}
