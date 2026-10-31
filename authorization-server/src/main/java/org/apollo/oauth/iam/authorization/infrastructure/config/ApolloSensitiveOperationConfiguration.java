package org.apollo.oauth.iam.authorization.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationPolicy;
import com.github.sparkzxl.iam.server.adaptive.FailClosedAdaptiveAuthenticationPolicy;
import com.github.sparkzxl.iam.server.assurance.AcrSatisfactionPolicy;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidenceStore;
import com.github.sparkzxl.iam.server.operation.SensitiveOperationConfirmationService;
import java.time.Clock;
import org.apollo.oauth.iam.authorization.application.sensitive.ApolloSensitiveOperationConfirmationAdapter;
import org.apollo.oauth.iam.authorization.application.sensitive.ApolloSensitiveOperationPolicy;
import org.apollo.oauth.iam.authorization.application.sensitive.SensitiveOperationAuditPublisher;
import org.apollo.oauth.iam.authorization.application.sensitive.SensitiveOperationChallengeStore;
import org.apollo.oauth.iam.authorization.application.sensitive.SensitiveOperationContextInvalidationService;
import org.apollo.oauth.iam.authorization.application.sensitive.SensitiveOperationEvidenceTracker;
import org.apollo.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties;
import org.apollo.oauth.iam.authorization.infrastructure.repository.RedisOperationConfirmationEvidenceStore;
import org.apollo.oauth.iam.authorization.infrastructure.repository.RedisSensitiveOperationChallengeStore;
import org.apollo.oauth.iam.authorization.infrastructure.repository.RedisSensitiveOperationEvidenceIndex;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ApolloSensitiveOperation配置。
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
@Configuration
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloSensitiveOperationConfiguration {

    /**
     * apolloSensitiveOperation策略。
     *
     * @param registry 注册表参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(ApolloSensitiveOperationPolicy.class)
    public ApolloSensitiveOperationPolicy apolloSensitiveOperationPolicy(VerificationMethodRegistry registry) {
        return new ApolloSensitiveOperationPolicy(registry);
    }

    /**
     * operationConfirmationEvidence存储。
     *
     * @param redisOps     redisOps参数
     * @param objectMapper objectMapper参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(OperationConfirmationEvidenceStore.class)
    public OperationConfirmationEvidenceStore operationConfirmationEvidenceStore(RedisOps redisOps,
                                                                                 ObjectMapper objectMapper) {
        return new RedisOperationConfirmationEvidenceStore(redisOps.getStringRedisTemplate(), objectMapper);
    }

    /**
     * sensitiveOperationConfirmation服务。
     *
     * @param policy        策略参数
     * @param evidenceStore evidenceStore参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(SensitiveOperationConfirmationService.class)
    public SensitiveOperationConfirmationService sensitiveOperationConfirmationService(
            ApolloSensitiveOperationPolicy policy,
            OperationConfirmationEvidenceStore evidenceStore) {
        return new SensitiveOperationConfirmationService(policy, evidenceStore,
                new AcrSatisfactionPolicy(), Clock.systemUTC());
    }

    /**
     * 创建 Apollo 宿主最小消费适配器。
     *
     * @param adaptivePolicy      自适应认证 fail-closed 策略
     * @param confirmationService 敏感操作确认服务
     * @param evidenceStore       一次性确认证据存储
     * @param hostPolicy          host策略参数
     * @return 敏感操作确认适配器
     */
    @Bean
    @ConditionalOnMissingBean(ApolloSensitiveOperationConfirmationAdapter.class)
    public ApolloSensitiveOperationConfirmationAdapter apolloSensitiveOperationConfirmationAdapter(
            ObjectProvider<AdaptiveAuthenticationPolicy> hostPolicy,
            SensitiveOperationConfirmationService confirmationService,
            OperationConfirmationEvidenceStore evidenceStore) {
        AdaptiveAuthenticationPolicy delegate = hostPolicy.getIfAvailable();
        // 无宿主风控部署时放行步进确认：确认强度由挑战流程的服务端因子校验保证；
        // 宿主装配风控 bean 后其决策优先（异常/缺决策仍被 fail-closed 包装器收敛为拒绝）。
        AdaptiveAuthenticationPolicy defaultAllow = request ->
                com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationDecision.builder(
                                com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationDecision.Decision.ALLOW,
                                "apollo-adaptive-fail-closed-v1")
                        .finalAcr(request.requiredAcr())
                        .build();
        FailClosedAdaptiveAuthenticationPolicy adaptivePolicy = new FailClosedAdaptiveAuthenticationPolicy(
                delegate == null ? defaultAllow : delegate,
                "apollo-adaptive-fail-closed-v1");
        return new ApolloSensitiveOperationConfirmationAdapter(
                adaptivePolicy, confirmationService, evidenceStore);
    }

    /**
     * 敏感操作步进挑战存储。
     *
     * @param redisOps     redisOps参数
     * @param objectMapper objectMapper参数
     * @return 挑战存储
     */
    @Bean
    @ConditionalOnMissingBean(SensitiveOperationChallengeStore.class)
    public SensitiveOperationChallengeStore sensitiveOperationChallengeStore(RedisOps redisOps,
                                                                             ObjectMapper objectMapper) {
        return new RedisSensitiveOperationChallengeStore(redisOps.getStringRedisTemplate(),
                objectMapper);
    }

    /**
     * 敏感操作证据追踪（主体级索引与消费标记）。
     *
     * @param redisOps redisOps参数
     * @return 证据追踪
     */
    @Bean
    @ConditionalOnMissingBean(SensitiveOperationEvidenceTracker.class)
    public SensitiveOperationEvidenceTracker sensitiveOperationEvidenceTracker(RedisOps redisOps) {
        return new RedisSensitiveOperationEvidenceIndex(redisOps.getStringRedisTemplate());
    }

    /**
     * 敏感操作步进审计发布器；安全审计未启用时降级 NO_OP。
     *
     * @param auditEventPublisherProvider 安全审计发布器 Provider
     * @return 审计发布器
     */
    @Bean
    @ConditionalOnMissingBean(SensitiveOperationAuditPublisher.class)
    public SensitiveOperationAuditPublisher sensitiveOperationAuditPublisher(
            ObjectProvider<IamAuditEventPublisher> auditEventPublisherProvider) {
        return new SensitiveOperationAuditPublisher(auditEventPublisherProvider.getIfAvailable());
    }

    /**
     * 步进链路时钟。
     *
     * @return UTC 时钟
     */
    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock sensitiveOperationClock() {
        return Clock.systemUTC();
    }

    /**
     * 上下文作废服务；bootstrap 显式开启（默认模板已开启）且配置了服务凭据时装配。
     *
     * @param challengeStore  挑战存储
     * @param evidenceTracker 证据追踪
     * @param properties      步进配置
     * @return 作废服务
     */
    @Bean
    @ConditionalOnProperty(prefix = "spark-iam.sensitive-operation.context-invalidation",
            name = "enabled", havingValue = "true")
    public SensitiveOperationContextInvalidationService sensitiveOperationContextInvalidationService(
            SensitiveOperationChallengeStore challengeStore,
            SensitiveOperationEvidenceTracker evidenceTracker,
            SensitiveOperationProperties properties) {
        return new SensitiveOperationContextInvalidationService(challengeStore, evidenceTracker,
                properties.getContextInvalidation().getServiceToken());
    }
}
