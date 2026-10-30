package org.apollo.oauth.iam.authorization.infrastructure;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import java.time.Duration;
import java.util.Optional;
import org.apollo.oauth.iam.authorization.application.service.InteractionCompletionStore;
import org.apollo.oauth.iam.authorization.domain.model.InteractionCompletion;
import org.apollo.oauth.iam.authorization.infrastructure.config.InteractionCompletionProperties;
import org.apollo.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 交互完成回执 Redis 存储。
 *
 * <p>内容仅含主体、租户与客户端稳定标识，供部署内可信网关查询；TTL 到期自动清理。
 * 序列化载荷是基础设施私有形态，领域模型保持框架无关。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-30
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam.interaction-completion", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(InteractionCompletionProperties.class)
public class RedisInteractionCompletionStore implements InteractionCompletionStore {

    private static final String PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "interaction-completion:";

    private final RedisOps redisOps;

    private final ObjectMapper objectMapper;

    private final Duration ttl;

    /**
     * 创建交互完成回执存储。
     *
     * @param redisOps     Redis 访问器
     * @param objectMapper JSON 序列化器
     * @param properties   完成回执配置
     */
    public RedisInteractionCompletionStore(
            RedisOps redisOps, ObjectMapper objectMapper, InteractionCompletionProperties properties) {
        this.redisOps = redisOps;
        this.objectMapper = objectMapper;
        this.ttl = Duration.ofSeconds(properties.getTtlSeconds());
    }

    /** {@inheritDoc} */
    @Override
    public void record(InteractionCompletion completion) {
        try {
            redisOps.getStringRedisTemplate().opsForValue()
                    .set(key(completion.interactionId()),
                            objectMapper.writeValueAsString(CompletionPayload.from(completion)), ttl);
        } catch (Exception exception) {
            // 回执是策略旁路通道：写入失败不阻断登录主流程，由查询方失败关闭兜底。
            throw new IllegalStateException("interaction completion record failed", exception);
        }
    }

    /** {@inheritDoc} */
    @Override
    public Optional<InteractionCompletion> find(String interactionId) {
        String payload = redisOps.getStringRedisTemplate().opsForValue().get(key(interactionId));
        if (payload == null || payload.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(payload, CompletionPayload.class).toDomain());
        } catch (Exception exception) {
            return Optional.empty();
        }
    }

    private String key(String interactionId) {
        return PREFIX + interactionId;
    }

    /**
     * 基础设施私有序列化载荷。
     */
    static final class CompletionPayload {

        private final String interactionId;
        private final String subject;
        private final String tenantId;
        private final String clientId;

        /**
         * 创建序列化载荷。
         *
         * @param interactionId 交互标识
         * @param subject        已认证主体
         * @param tenantId       主体租户
         * @param clientId       被授权客户端
         */
        @JsonCreator
        CompletionPayload(
                @JsonProperty("interactionId") String interactionId,
                @JsonProperty("subject") String subject,
                @JsonProperty("tenantId") String tenantId,
                @JsonProperty("clientId") String clientId) {
            this.interactionId = interactionId;
            this.subject = subject;
            this.tenantId = tenantId;
            this.clientId = clientId;
        }

        /**
         * 从领域模型构造载荷。
         *
         * @param completion 完成回执
         * @return 序列化载荷
         */
        static CompletionPayload from(InteractionCompletion completion) {
            return new CompletionPayload(
                    completion.interactionId(),
                    completion.subject(),
                    completion.tenantId(),
                    completion.clientId());
        }

        /**
         * 还原领域模型。
         *
         * @return 完成回执
         */
        InteractionCompletion toDomain() {
            return new InteractionCompletion(interactionId, subject, tenantId, clientId);
        }
    }
}
