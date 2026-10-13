package org.apollo.oauth.iam.federation.social.login.domain.repository;

import java.time.Duration;
import java.util.Optional;

/**
 * <p>
 * 框架社交 state 与授权交互的服务端关联索引。
 * </p>
 *
 * <p>SparkIAM 独占协议 state，Apollo 只维护 {@code frameworkState -> interactionId} 的服务端绑定：
 * 发起社交授权时写入，回调时原子消费一次。索引不得接受客户端提交的 interactionId。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23
 */
public interface SocialInteractionStateIndex {

    /**
     * 保存 state 与授权交互的绑定
     *
     * @param state         框架生成的 state
     * @param interactionId 授权交互标识
     * @param timeToLive    绑定存活时间
     */
    void save(String state, String interactionId, Duration timeToLive);

    /**
     * 原子消费 state 对应的授权交互标识
     *
     * @param state 框架生成的 state
     * @return 匹配且未过期的 interactionId
     */
    Optional<String> consume(String state);
}
