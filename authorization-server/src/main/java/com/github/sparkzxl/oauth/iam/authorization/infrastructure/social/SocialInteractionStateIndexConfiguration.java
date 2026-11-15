package com.github.sparkzxl.oauth.iam.authorization.infrastructure.social;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.SocialInteractionStateIndex;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.InMemorySocialInteractionStateIndex;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 社交 state 索引装配。
 * </p>
 *
 * <p>存在 Redis 时使用 Redis 共享实现（多节点可直接消费同一 state）；没有 Redis 时才退化为单节点
 * 内存实现。宿主可以自己提供 {@link SocialInteractionStateIndex} bean 覆盖该选择。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23
 */
@Configuration(proxyBeanMethods = false)
@IamFeatureEnabled("social")
public class SocialInteractionStateIndexConfiguration {

    /**
     * 创建社交 state 索引
     *
     * @param redisOpsProvider Redis 操作入口
     * @return Redis 共享实现或单节点内存实现
     */
    @Bean
    @ConditionalOnMissingBean(SocialInteractionStateIndex.class)
    public SocialInteractionStateIndex socialInteractionStateIndex(
            ObjectProvider<RedisOps> redisOpsProvider) {
        RedisOps redisOps = redisOpsProvider.getIfAvailable();
        return redisOps == null
                ? new InMemorySocialInteractionStateIndex()
                : new RedisSocialInteractionStateIndex(redisOps);
    }
}
