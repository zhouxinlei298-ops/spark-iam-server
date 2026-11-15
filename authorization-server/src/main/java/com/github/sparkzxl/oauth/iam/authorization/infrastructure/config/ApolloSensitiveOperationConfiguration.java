package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.server.adaptive.AdaptiveAuthenticationPolicy;
import com.github.sparkzxl.iam.server.adaptive.FailClosedAdaptiveAuthenticationPolicy;
import com.github.sparkzxl.iam.server.assurance.AcrSatisfactionPolicy;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidenceStore;
import com.github.sparkzxl.iam.server.operation.SensitiveOperationConfirmationService;
import com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyService;
import com.github.sparkzxl.iam.webauthn.WebAuthnVerificationMethodHandler;
import java.time.Clock;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;
import com.github.sparkzxl.oauth.iam.authorization.application.port.SensitiveOperationSwitchPort;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.ApolloSensitiveOperationConfirmationAdapter;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.ApolloSensitiveOperationPolicy;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationAuditPublisher;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationChallengeStore;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationContextInvalidationService;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationEvidenceTracker;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationWebAuthnHandlerProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.PasskeyCredentialMapper;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.WebAuthnChallengeMapper;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RedisOperationConfirmationEvidenceStore;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RedisSensitiveOperationChallengeStore;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.RedisSensitiveOperationEvidenceIndex;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.StepUpWebAuthnChallengeStore;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository.StepUpWebAuthnCredentialStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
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
     * 步进专用 WebAuthn 处理器：独立的凭据 / 挑战存储（{@code ForStepUp} 方法，显式主体归属租户），
     * 与登录 / 附加验证共享的处理器隔离。
     *
     * <p>以端口类型暴露、处理器实例不注册为 {@code VerificationMethodHandler} Bean——
     * 否则会被 {@code VerificationMethodRegistry} 收集，重复登记 WEBAUTHN 方法。</p>
     *
     * @param ceremonyService WebAuthn ceremony 服务
     * @param passkeyMapper   Passkey Mapper
     * @param challengeMapper WebAuthn 挑战 Mapper
     * @param rpPort          租户 / 客户端 RP 配置端口（租户 RP 配置查询本身不依赖请求租户）
     * @param clock           应用时钟
     * @return 步进专用处理器端口
     */
    @Bean
    @ConditionalOnBean(WebAuthnCeremonyService.class)
    @ConditionalOnMissingBean(SensitiveOperationWebAuthnHandlerProvider.class)
    public SensitiveOperationWebAuthnHandlerProvider sensitiveOperationWebAuthnHandlerProvider(
            WebAuthnCeremonyService ceremonyService,
            PasskeyCredentialMapper passkeyMapper,
            WebAuthnChallengeMapper challengeMapper,
            WebAuthnRelyingPartyPort rpPort,
            Clock clock) {
        VerificationMethodHandler handler = new WebAuthnVerificationMethodHandler(ceremonyService,
                new StepUpWebAuthnCredentialStore(passkeyMapper, clock),
                new StepUpWebAuthnChallengeStore(challengeMapper, clock),
                (tenantId, clientId) -> rpPort.resolve(tenantId, clientId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "webauthn rp configuration is unavailable")));
        return () -> handler;
    }

    /**
     * 敏感操作总开关端口：方法引用直连 properties 实例，ConfigurationPropertiesRebinder
     * 热重绑后返回新值（0013 §4，验收含「不重启生效」）。
     *
     * @param properties 步进配置
     * @return 总开关端口
     */
    @Bean
    @ConditionalOnMissingBean(SensitiveOperationSwitchPort.class)
    public SensitiveOperationSwitchPort sensitiveOperationSwitchPort(SensitiveOperationProperties properties) {
        return properties::isEnabled;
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
