package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventPublisher;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.event.SparkRefreshTokenReplayAuditEventPublisher;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 保留 SparkIAM 已装配的授权服务器事件发布器，并在其外层增加刷新令牌重放审计映射。
 * </p>
 * <p>
 * 该装配直接依赖协议子域的事件类型，因此归属 protocol；安全审计开关仍然复用
 * {@code spark-iam.security-audit.enabled}，避免 {@code iam.shared} 反向依赖业务子域。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12
 */
@Configuration
@IamFeatureEnabled("security-audit")
public class SparkTokenReplayAuditConfiguration {

    /**
     * 在 SparkIAM 授权服务器事件发布器外层增加重放审计映射。
     *
     * @param auditEventPublisher 可靠审计发布器
     * @return 授权服务器事件发布器后处理器
     */
    @Bean
    public static BeanPostProcessor refreshTokenReplayAuditEventPublisherPostProcessor(
            IamAuditEventPublisher auditEventPublisher) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof AuthorizationServerEventPublisher) {
                    return new SparkRefreshTokenReplayAuditEventPublisher(
                            (AuthorizationServerEventPublisher) bean, auditEventPublisher);
                }
                return bean;
            }
        };
    }
}
