package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import com.github.sparkzxl.oauth.iam.authorization.application.service.InteractionTotpEnrollmentStore;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionTotpEnrollment;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Redis 承载的一次性待确认 TOTP 绑定材料。
 * </p>
 *
 * <p>材料与已绑定 TOTP secret 使用同一加密端口（{@code VerificationSecretCipher}）保护，
 * 不引入第二套密钥；读取失败、密文损坏或密钥不可用时一律按"不存在"fail-closed，
 * 由调用方回落到稳定错误码。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-15
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class RedisInteractionTotpEnrollmentStore implements InteractionTotpEnrollmentStore {

    private static final String PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "totp-enrollment:";
    private static final String ATTEMPT_SUFFIX = ":attempts";
    private static final DefaultRedisScript<String> GET_AND_DELETE = script();

    private final RedisOps redisOps;
    private final ObjectMapper objectMapper;
    private final VerificationSecretCipher secretCipher;

    /**
     * RedisInteractionTotpEnrollmentStore构造器。
     *
     * @param redisOps     redisOps参数
     * @param objectMapper objectMapper参数
     * @param secretCipher 密钥Cipher参数
     */
    public RedisInteractionTotpEnrollmentStore(RedisOps redisOps, ObjectMapper objectMapper,
                                               VerificationSecretCipher secretCipher) {
        this.redisOps = redisOps;
        this.objectMapper = objectMapper;
        this.secretCipher = secretCipher;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(InteractionTotpEnrollment enrollment, Duration ttl) {
        redisOps.getStringRedisTemplate().opsForValue().set(key(enrollment.interactionId()), protect(enrollment), ttl);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<InteractionTotpEnrollment> find(String interactionId) {
        return restore(redisOps.getStringRedisTemplate().opsForValue().get(key(interactionId)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<InteractionTotpEnrollment> consume(String interactionId) {
        String encrypted = redisOps.getStringRedisTemplate().execute(GET_AND_DELETE,
                Collections.singletonList(key(interactionId)));
        redisOps.del(attemptKey(interactionId));
        return restore(encrypted);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int recordFailedAttempt(String interactionId, Duration ttl) {
        Long attempts = redisOps.getStringRedisTemplate().opsForValue().increment(attemptKey(interactionId));
        if (attempts != null && attempts == 1L) {
            redisOps.getStringRedisTemplate().expire(attemptKey(interactionId), ttl);
        }
        return attempts == null || attempts > Integer.MAX_VALUE ? Integer.MAX_VALUE : attempts.intValue();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void remove(String interactionId) {
        redisOps.del(key(interactionId), attemptKey(interactionId));
    }

    private Optional<InteractionTotpEnrollment> restore(String encrypted) {
        if (encrypted == null || encrypted.isEmpty()) {
            return Optional.empty();
        }
        try {
            InteractionTotpEnrollment enrollment = objectMapper.readValue(secretCipher.decrypt(encrypted),
                    InteractionTotpEnrollment.class);
            if (isExpired(enrollment)) {
                // 过期判定只在这里实现一次：调用方（发起绑定、完成绑定、读取二维码材料）无需各自再判。
                remove(enrollment.interactionId());
                return Optional.empty();
            }
            return Optional.of(enrollment);
        } catch (RuntimeException | IOException exception) {
            return Optional.empty();
        }
    }

    private static boolean isExpired(InteractionTotpEnrollment enrollment) {
        return enrollment.expiresAt() != null && !enrollment.expiresAt().isAfter(Instant.now());
    }

    private String protect(InteractionTotpEnrollment enrollment) {
        try {
            return secretCipher.encrypt(objectMapper.writeValueAsString(enrollment));
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to protect pending TOTP enrollment", exception);
        }
    }

    private static DefaultRedisScript<String> script() {
        DefaultRedisScript<String> script = new DefaultRedisScript<>();
        script.setResultType(String.class);
        script.setScriptText("local value = redis.call('GET', KEYS[1]); if value then redis.call('DEL', KEYS[1]); end; return value;");
        return script;
    }

    private String key(String interactionId) {
        // interactionId 为服务端生成的无花括号 opaque 标识：材料键与尝试计数键共用同一
        // hash tag，保证 remove() 的多键 DEL 在 Redis Cluster 下同槽原子执行。
        return PREFIX + "{" + interactionId + "}";
    }

    private String attemptKey(String interactionId) {
        return key(interactionId) + ATTEMPT_SUFFIX;
    }
}
