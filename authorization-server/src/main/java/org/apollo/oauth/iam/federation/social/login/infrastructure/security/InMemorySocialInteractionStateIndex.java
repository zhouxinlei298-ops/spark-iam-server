package org.apollo.oauth.iam.federation.social.login.infrastructure.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.iam.federation.social.login.domain.repository.SocialInteractionStateIndex;

/**
 * <p>
 * 基于内存的社交 state 索引。
 * </p>
 *
 * <p>仅适用于单节点部署：只有当容器中不存在 Redis 时才会被
 * {@code SocialInteractionStateIndexConfiguration} 选用；多节点部署必须使用
 * {@code RedisSocialInteractionStateIndex}，不得回退为本地内存。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23
 */
public class InMemorySocialInteractionStateIndex implements SocialInteractionStateIndex {

    private final Map<String, Binding> bindings = new ConcurrentHashMap<>();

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
        bindings.put(state, new Binding(interactionId, Instant.now().plus(ttl)));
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
        Binding binding = bindings.remove(state);
        if (binding == null || !binding.expiresAt.isAfter(Instant.now())) {
            return Optional.empty();
        }
        return Optional.of(binding.interactionId);
    }

    /**
     * state 绑定
     *
     * @author zhouxinlei
     * @since 2026-09-23
     */
    private static final class Binding {

        private final String interactionId;
        private final Instant expiresAt;

        private Binding(String interactionId, Instant expiresAt) {
            this.interactionId = interactionId;
            this.expiresAt = expiresAt;
        }
    }
}
