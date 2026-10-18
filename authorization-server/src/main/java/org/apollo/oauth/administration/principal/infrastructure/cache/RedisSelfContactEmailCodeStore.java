package org.apollo.oauth.administration.principal.infrastructure.cache;

import com.github.sparkzxl.cache.redis.RedisOps;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Arrays;
import java.util.Objects;
import org.apollo.oauth.administration.principal.application.port.SelfContactEmailCodeStore;
import org.apollo.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Redis 自服务邮箱变更验证码存储
 * </p>
 * <p>键使用租户、用户与目标邮箱的 SHA-256 摘要，不把邮箱、验证码明文写入 Redis 键或值。
 * 验证码值仅保存带绑定信息的摘要，并通过 Lua 保证校验、失败计数与消费的原子性。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@Component
public class RedisSelfContactEmailCodeStore implements SelfContactEmailCodeStore {

    private static final String PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "self-contact-email:";
    private static final Duration CODE_TTL = Duration.ofMinutes(5);
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final int MAX_SEND_COUNT = 3;
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final DefaultRedisScript<Long> ACQUIRE_QUOTA = new DefaultRedisScript<>(
            "local count = redis.call('INCR', KEYS[1]); "
                    + "if count == 1 then redis.call('PEXPIRE', KEYS[1], tonumber(ARGV[1])); end; "
                    + "if count > tonumber(ARGV[2]) then return 0; end; return 1;", Long.class);
    private static final DefaultRedisScript<Long> ISSUE = new DefaultRedisScript<>(
            "redis.call('SET', KEYS[1], ARGV[1], 'PX', tonumber(ARGV[2])); "
                    + "redis.call('DEL', KEYS[2]); return 1;", Long.class);
    private static final DefaultRedisScript<Long> VERIFY = new DefaultRedisScript<>(
            "local expected = redis.call('GET', KEYS[1]); if not expected then return 0; end; "
                    + "if expected ~= ARGV[1] then local attempts = redis.call('INCR', KEYS[2]); "
                    + "if attempts == 1 then redis.call('PEXPIRE', KEYS[2], tonumber(ARGV[2])); end; "
                    + "if attempts >= tonumber(ARGV[3]) then redis.call('DEL', KEYS[1], KEYS[2]); end; "
                    + "return 0; end; redis.call('DEL', KEYS[1], KEYS[2], KEYS[3]); return 1;", Long.class);

    private final RedisOps redisOps;

    /**
     * 创建 Redis 存储。
     *
     * @param redisOps Redis 操作组件
     */
    public RedisSelfContactEmailCodeStore(RedisOps redisOps) {
        this.redisOps = Objects.requireNonNull(redisOps, "redisOps must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean tryAcquireSendQuota(String tenantId, Long userId, String email) {
        Objects.requireNonNull(email, "email must not be null");
        try {
            Long allowed = redisOps.getStringRedisTemplate().execute(ACQUIRE_QUOTA,
                    Arrays.asList(sendQuotaKey(tenantId, userId)),
                    String.valueOf(WINDOW.toMillis()), String.valueOf(MAX_SEND_COUNT));
            return Long.valueOf(1L).equals(allowed);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean issue(String tenantId, Long userId, String email, String code) {
        String binding = binding(tenantId, userId, email);
        try {
            Long issued = redisOps.getStringRedisTemplate().execute(ISSUE,
                    Arrays.asList(codeKey(binding), attemptKey(binding)),
                    verificationValue(binding, code), String.valueOf(CODE_TTL.toMillis()));
            return Long.valueOf(1L).equals(issued);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean verify(String tenantId, Long userId, String email, String code) {
        String binding = binding(tenantId, userId, email);
        try {
            Long verified = redisOps.getStringRedisTemplate().execute(VERIFY,
                    Arrays.asList(codeKey(binding), attemptKey(binding), sendQuotaKey(tenantId, userId)),
                    verificationValue(binding, code), String.valueOf(WINDOW.toMillis()),
                    String.valueOf(MAX_FAILED_ATTEMPTS));
            return Long.valueOf(1L).equals(verified);
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private static String binding(String tenantId, Long userId, String email) {
        return tenantId + "|" + userId + "|" + email;
    }

    private static String codeKey(String binding) {
        return PREFIX + "code:" + hash(binding);
    }

    private static String attemptKey(String binding) {
        return PREFIX + "attempts:" + hash(binding);
    }

    private static String sendQuotaKey(String tenantId, Long userId) {
        return PREFIX + "send-quota:" + hash(tenantId + "|" + userId);
    }

    private static String verificationValue(String binding, String code) {
        return hash(binding + "|" + code);
    }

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
