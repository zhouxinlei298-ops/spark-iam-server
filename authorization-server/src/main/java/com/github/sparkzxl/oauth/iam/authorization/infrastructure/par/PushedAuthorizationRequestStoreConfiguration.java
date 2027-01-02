package com.github.sparkzxl.oauth.iam.authorization.infrastructure.par;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.redis.par.RedisPushedAuthorizationRequestStore;
import com.github.sparkzxl.iam.server.par.PushedAuthorizationRequestStore;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * PAR（RFC 9126）引用存储装配。
 * </p>
 *
 * <p>存储 Bean 的存在与否就是框架侧 PAR 能力的开关：注册后 PAR 端点、Discovery 字段与
 * {@code /oauth/authorize} 的 {@code request_uri} 消费同时生效；未注册时这些能力全部不可达。</p>
 *
 * <p>该能力按部署级配置 {@code spark-iam.authorization-server.par.enabled} 打开，默认关闭，
 * 因此上线顺序仍是"先部署代码、再按环境开启"。开启时必须存在 Redis：本仓是多实例部署，
 * 进程内存储会让同一引用在不同节点上互不可见，因此这里直接启动失败，不回落内存实现。</p>
 *
 * <p>回滚：把 {@code par.enabled} 置为 false 即可让端点与 Discovery 字段一起消失。回滚前必须确认没有
 * 客户端仍在把用户跳转到已签发的 {@code request_uri}，否则这些用户需要重新发起登录。</p>
 *
 * <p>依赖性质说明：本配置注册的是框架 A 类端口 {@link PushedAuthorizationRequestStore}；
 * 装配时实例化的 {@link RedisPushedAuthorizationRequestStore} 属框架 B 类实现（1.x 内保持源码兼容）。
 * 框架未提供该端口的 Redis bean，且宿主必须绑定部署级 key 前缀，故此处直接实例化实现类。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class PushedAuthorizationRequestStoreConfiguration {

    /**
     * 创建 Redis 支撑的 PAR 引用存储。
     *
     * @param redisOpsProvider Redis 操作入口
     * @return PAR 引用存储
     * @throws IllegalStateException 开启 PAR 但缺少 Redis 时抛出
     */
    @Bean
    @ConditionalOnMissingBean(PushedAuthorizationRequestStore.class)
    @ConditionalOnProperty(prefix = "spark-iam.authorization-server.par", name = "enabled", havingValue = "true")
    public PushedAuthorizationRequestStore pushedAuthorizationRequestStore(
            ObjectProvider<RedisOps> redisOpsProvider) {
        RedisOps redisOps = redisOpsProvider.getIfAvailable();
        if (redisOps == null) {
            throw new IllegalStateException("PAR requires Redis: spark-iam.authorization-server.par.enabled=true "
                    + "but no RedisOps bean is available; multi-instance deployments must not fall back to "
                    + "in-memory pushed authorization storage. Provide Redis or disable PAR.");
        }
        return new RedisPushedAuthorizationRequestStore(redisOps.getStringRedisTemplate(),
                CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX);
    }
}
