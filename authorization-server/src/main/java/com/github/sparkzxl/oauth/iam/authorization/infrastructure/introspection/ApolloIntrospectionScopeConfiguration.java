package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.revocation.TokenIntrospectionScopePolicy;
import com.github.sparkzxl.iam.server.revocation.TokenIntrospectionFieldContributor;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileQuery;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 内省范围策略装配：默认不生效，{@code spark.iam.introspection.scope.enabled=true} 时才注册策略 Bean。
 * </p>
 *
 * <p>框架自动配置以 {@code ObjectProvider<TokenIntrospectionScopePolicy>} 注入本 Bean；没有它时
 * 继续使用框架默认「同 client」策略，因此关闭开关即回到现状，可作为单点回滚。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
@Configuration
@EnableConfigurationProperties(ApolloIntrospectionScopeProperties.class)
public class ApolloIntrospectionScopeConfiguration {

    /**
     * 注册跨客户端内省限流器；可被宿主测试或替代实现覆盖。
     *
     * @param redisOps   Redis 操作组件；启用范围化内省却没有 Redis 时启动立即失败，避免悄悄退化为「全部拒绝」
     * @param properties 内省范围配置
     * @return 跨客户端内省限流器
     */
    @Bean
    @ConditionalOnProperty(prefix = "spark.iam.introspection.scope", name = "enabled", havingValue = "true")
    public ApolloIntrospectionRateLimiter apolloIntrospectionRateLimiter(
            RedisOps redisOps, ApolloIntrospectionScopeProperties properties) {
        return new RedisApolloIntrospectionRateLimiter(redisOps, properties);
    }

    /**
     * 注册范围化内省策略；未启用时框架默认策略继续生效。
     *
     * @param registeredClientRepository 注册客户端仓库
     * @param properties                 内省范围配置
     * @param rateLimiter                跨客户端内省限流器
     * @param auditEventPublisherProvider 可选可靠审计发布器
     * @return 宿主范围化内省策略
     */
    @Bean
    @ConditionalOnProperty(prefix = "spark.iam.introspection.scope", name = "enabled", havingValue = "true")
    public TokenIntrospectionScopePolicy apolloTenantIntrospectionScopePolicy(
            RegisteredClientRepository registeredClientRepository,
            ApolloIntrospectionScopeProperties properties,
            ApolloIntrospectionRateLimiter rateLimiter,
            ObjectProvider<IamAuditEventPublisher> auditEventPublisherProvider,
            ObjectProvider<ApplicationProtocolProfileQuery> profileQueryProvider) {
        return new ApolloTenantIntrospectionScopePolicy(registeredClientRepository, properties, rateLimiter,
                new ApolloIntrospectionAuditRecorder(auditEventPublisherProvider.getIfAvailable()),
                profileQueryProvider.getIfAvailable());
    }

    /**
     * 注册内省扩展字段贡献实现；与范围策略同一开关，未启用时框架保持零附加字段。
     *
     * @param registeredClientRepository 注册客户端仓库
     * @param properties                 内省范围配置
     * @return 内省扩展字段贡献实现
     */
    @Bean
    @ConditionalOnProperty(prefix = "spark.iam.introspection.scope", name = "enabled", havingValue = "true")
    public TokenIntrospectionFieldContributor apolloIntrospectionFieldContributor(
            RegisteredClientRepository registeredClientRepository,
            ApolloIntrospectionScopeProperties properties,
            ObjectProvider<ApplicationProtocolProfileQuery> profileQueryProvider) {
        return new ApolloIntrospectionFieldContributor(registeredClientRepository, properties,
                profileQueryProvider.getIfAvailable());
    }
}
