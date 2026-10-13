package org.apollo.oauth.iam.authentication.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationPolicy;
import com.github.sparkzxl.iam.server.adaptive.FailClosedAdaptiveAuthenticationPolicy;
import com.github.sparkzxl.iam.server.assurance.AcrSatisfactionPolicy;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidenceStore;
import com.github.sparkzxl.iam.server.operation.SensitiveOperationConfirmationService;
import java.time.Clock;
import org.apollo.oauth.iam.authentication.application.sensitive.ApolloSensitiveOperationConfirmationAdapter;
import org.apollo.oauth.iam.authentication.application.sensitive.ApolloSensitiveOperationPolicy;
import org.apollo.oauth.iam.authentication.infrastructure.repository.RedisOperationConfirmationEvidenceStore;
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
        FailClosedAdaptiveAuthenticationPolicy adaptivePolicy = new FailClosedAdaptiveAuthenticationPolicy(
                delegate == null ? request -> null : delegate,
                "apollo-adaptive-fail-closed-v1");
        return new ApolloSensitiveOperationConfirmationAdapter(
                adaptivePolicy, confirmationService, evidenceStore);
    }
}
