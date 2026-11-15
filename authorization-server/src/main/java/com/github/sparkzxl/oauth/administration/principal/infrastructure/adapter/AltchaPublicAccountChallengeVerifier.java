package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Base64;
import java.util.Objects;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountChallengeVO;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountChallengeVerifier;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountChallengeProperties;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/**
 * <p>
 * ALTCHA 自托管挑战适配器：签发与校验全程本地完成，Redis 仅承担一次性消费登记；
 * 任何依赖故障、校验失败或重放都拒绝，不向调用方区分具体原因。由
 * {@code PublicAccountChallengeConfiguration} 在显式启用时装配为主实现。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-23 20:00:00
 */
public class AltchaPublicAccountChallengeVerifier implements PublicAccountChallengeVerifier {

    private static final Logger log = LoggerFactory.getLogger(AltchaPublicAccountChallengeVerifier.class);
    private static final String CONSUME_PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX
            + "public-account:challenge-consume:";
    private static final DefaultRedisScript<Long> CONSUME = new DefaultRedisScript<>(
            "if redis.call('SET', KEYS[1], '1', 'NX', 'EX', ARGV[1]) then return 1 else return 0 end",
            Long.class);

    private final AltchaChallengeProtocol protocol;
    private final RedisOps redisOps;

    /**
     * 创建 ALTCHA 挑战适配器；仅在配置显式启用时装配，缺密钥即启动失败，不留降级放行。
     *
     * @param properties   挑战配置
     * @param clock        命名服务端时钟
     * @param redisOps     Redis 操作组件
     * @param objectMapper JSON 序列化器
     * @throws IllegalArgumentException 配置非法（密钥缺失或过短、参数越界）时抛出
     */
    public AltchaPublicAccountChallengeVerifier(PublicAccountChallengeProperties properties, Clock clock,
                                                RedisOps redisOps, ObjectMapper objectMapper) {
        byte[] secret = tryBase64(properties.getSecret());
        if (secret == null || secret.length < 32) {
            secret = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        }
        this.protocol = new AltchaChallengeProtocol(clock, secret, properties.getMaxnumber(),
                properties.getExpiresInSeconds(), objectMapper);
        this.redisOps = Objects.requireNonNull(redisOps, "redisOps must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean available() {
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PublicAccountChallengeVO issue(String tenant, String purpose, String flowId, String action) {
        return new PublicAccountChallengeVO(protocol.issue(tenant, purpose, flowId, action),
                remainingSeconds());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean verify(String tenant, String purpose, String flowId, String action,
                          String response, String clientAddress) {
        AltchaChallengeProtocol.Result result = protocol.verify(response, tenant, purpose, flowId, action);
        if (result.outcome != AltchaChallengeProtocol.Outcome.VERIFIED) {
            log.warn("public account challenge rejected: outcome={}", result.outcome);
            return false;
        }
        try {
            StringRedisTemplate template = redisOps.getStringRedisTemplate();
            Long consumed = template.execute(CONSUME, java.util.Collections.singletonList(
                            CONSUME_PREFIX + result.challengeHex),
                    String.valueOf(Math.max(60L, remainingSeconds() + 60L)));
            if (consumed == null || consumed != 1L) {
                log.warn("public account challenge replay blocked");
                return false;
            }
            return true;
        } catch (RuntimeException exception) {
            log.warn("public account challenge consumption unavailable, fail closed");
            return false;
        }
    }

    private long remainingSeconds() {
        return protocol.expiresInSeconds();
    }

    private static byte[] tryBase64(String value) {
        try {
            return Base64.getDecoder().decode(value);
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
