package org.apollo.oauth.bootstrap.config;

import com.github.sparkzxl.iam.redis.logout.RedisTrustedLogoutIntentStore;
import com.github.sparkzxl.iam.server.logout.InMemoryTrustedLogoutIntentStore;
import com.github.sparkzxl.iam.server.logout.TrustedLogoutIntentStore;
import com.github.sparkzxl.iam.server.logout.TrustedSsoSessionRevoker;
import com.github.sparkzxl.iam.spring.web.server.logout.TrustedLogoutIntentConsumer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 可信退出意图的宿主装配。
 *
 * <p>有共享 Redis 时使用 {@link RedisTrustedLogoutIntentStore}（跨实例共享）；否则退化为显式内存实现，
 * 仅适合单实例与测试。消费编排仅在固定会话撤销端口存在时创建。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(org.apollo.oauth.bootstrap.config.TrustedLogoutIntentProperties.class)
public class TrustedLogoutIntentConfiguration {

    /**
     * 创建意图存储；Redis 可用时优先共享实现。
     *
     * @param redis Redis 模板提供者
     * @return 存储
     */
    @Bean
    @ConditionalOnMissingBean(TrustedLogoutIntentStore.class)
    public TrustedLogoutIntentStore trustedLogoutIntentStore(
            ObjectProvider<StringRedisTemplate> redis) {
        StringRedisTemplate template = redis.getIfAvailable();
        return template == null
                ? new InMemoryTrustedLogoutIntentStore()
                : new RedisTrustedLogoutIntentStore(template);
    }

    /**
     * 客户端策略提供者：白名单内客户端允许可信意图，其余保持登记策略。
     *
     * @param properties 签发配置
     * @return 策略提供者
     */
    @Bean
    @ConditionalOnMissingBean(com.github.sparkzxl.iam.spring.web.server.logout.TrustedLogoutIntentPolicyProvider.class)
    public com.github.sparkzxl.iam.spring.web.server.logout.TrustedLogoutIntentPolicyProvider
            trustedLogoutIntentPolicyProvider(TrustedLogoutIntentProperties properties,
                    org.apollo.oauth.iam.authorization.infrastructure.policy.LogoutConfirmationPolicyQuery query) {
        return (clientId, registered) -> {
            com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy fromDb = query.find(clientId);
            if (fromDb != null) {
                return fromDb;
            }
            if (properties.getTrustedClients() != null
                    && properties.getTrustedClients().contains(clientId)) {
                return com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy.TRUSTED_INTENT_ALLOWED;
            }
            // 需求：默认无退出确认；仅 DB 显式配置 CONFIRMATION_REQUIRED 的客户端（如 master）走确认页。
            return com.github.sparkzxl.iam.core.oauth2.LogoutConfirmationPolicy.TRUSTED_INTENT_ALLOWED;
        };
    }

    /**
     * 创建消费编排；缺少固定会话撤销端口时不创建。
     *
     * @param store 存储
     * @param revoker 固定会话撤销端口
     * @return 消费编排或 null（不注册）
     */
    @Bean
    @ConditionalOnMissingBean(TrustedLogoutIntentConsumer.class)
    public TrustedLogoutIntentConsumer trustedLogoutIntentConsumer(
            TrustedLogoutIntentStore store, ObjectProvider<TrustedSsoSessionRevoker> revoker,
            ObjectProvider<com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener>
                    listener) {
        TrustedSsoSessionRevoker sessionRevoker = revoker.getIfAvailable();
        return sessionRevoker == null
                ? null
                : new TrustedLogoutIntentConsumer(store, sessionRevoker, listener.getIfAvailable());
    }
}
