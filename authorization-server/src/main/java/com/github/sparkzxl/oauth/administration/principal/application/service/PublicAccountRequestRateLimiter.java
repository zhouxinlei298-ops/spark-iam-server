package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.cache.redis.RedisOps;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Collections;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 公共账号流程请求限流器
 * </p>
 * <p>
 * 基于租户、动作、账号标识和来源地址构造 Redis 原子计数键，为匿名注册与密码重置入口提供固定窗口限流。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:18:00
 */
@Service
public class PublicAccountRequestRateLimiter {
    private static final DefaultRedisScript<Long> INCREMENT = new DefaultRedisScript<>(
            "local count = redis.call('INCR', KEYS[1]); "
                    + "if count == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]); end; "
                    + "return count;", Long.class);

    private final RedisOps redisOps;

    /**
     * 创建公共账号流程请求限流器
     *
     * @param redisOps Redis 操作组件
     */
    public PublicAccountRequestRateLimiter(RedisOps redisOps) {
        this.redisOps = redisOps;
    }

    /**
     * 判断请求是否允许通过限流
     *
     * @param tenant        租户 ID
     * @param action        动作标识
     * @param identifier    账号标识
     * @param remoteAddress 来源地址
     * @param limit         窗口内允许的最大请求次数
     * @param window        限流窗口
     * @return 未超过限制时返回 {@code true}；参数无效或 Redis 异常时返回 {@code false}
     */
    public boolean allow(String tenant, String action, String identifier, String remoteAddress,
                         int limit, Duration window) {
        if (StringUtils.isBlank(tenant) || StringUtils.isBlank(action) || limit <= 0
                || window == null || window.isNegative() || window.isZero()) {
            return false;
        }
        // 各维度独立建键，换 IP 不能重置账号预算；部分预留失败保守消耗，不宣称跨槽原子。
        return reserve("GLOBAL", "", action, "", "", (long) limit * 1000, window)
                && reserve("TENANT", tenant, action, "", "", (long) limit * 100, window)
                && reserve("SOURCE", tenant, action, "", StringUtils.defaultString(remoteAddress),
                        StringUtils.isBlank(identifier) ? limit : (long) limit * 5, window)
                && (StringUtils.isBlank(identifier) || reserve("IDENTIFIER", tenant, action, identifier, "", limit, window));
    }

    /** 对一个固定维度原子预留窗口预算，拒绝缺少结果或 Redis 故障。 */
    private boolean reserve(String dimension, String tenant, String action, String identifier, String address,
                            long limit, Duration window) {
        String key = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "public-account-rate:"
                + dimension + ":" + hash(tenant.length() + ":" + tenant + action.length() + ":" + action
                + identifier.length() + ":" + identifier + address.length() + ":" + address);
        try {
            Long count = redisOps.getStringRedisTemplate().execute(INCREMENT, Collections.singletonList(key),
                    String.valueOf(window.toMillis()));
            return count != null && count > 0 && count <= limit;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    /**
     * 计算限流键的 SHA-256 摘要
     *
     * @param value 原始键内容
     * @return 十六进制摘要
     */
    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte item : digest) {
                result.append(String.format("%02x", item));
            }
            return result.toString();
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
