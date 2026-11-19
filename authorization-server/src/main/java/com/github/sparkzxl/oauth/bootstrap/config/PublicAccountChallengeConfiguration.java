package com.github.sparkzxl.oauth.bootstrap.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import java.time.Clock;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountChallengeVerifier;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.AltchaPublicAccountChallengeVerifier;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountChallengeProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * <p>
 * 公开账号 ALTCHA 挑战装配：仅当 {@code spark.iam.public-account.challenge.altcha.enabled=true} 时注册
 * 真实适配器并使其成为主实现；默认保持不可用拒绝适配器，配置非法或缺密钥启动失败，不留降级放行。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-23 20:00:00
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PublicAccountChallengeProperties.class)
public class PublicAccountChallengeConfiguration {

    /**
     * 挑战过期判定的服务端时钟
     *
     * @return 系统默认时区时钟
     */
    @Bean
    public Clock publicAccountChallengeClock() {
        return Clock.systemDefaultZone();
    }

    /**
     * ALTCHA 挑战适配器，显式启用时作为主实现覆盖默认拒绝装配
     *
     * @param properties   挑战配置
     * @param clock        服务端时钟
     * @param redisOps     Redis 操作组件
     * @param objectMapper JSON 序列化器
     * @return 主挑战端口实现
     */
    @Bean
    @Primary
    @Conditional(AltchaChallengeEnabled.class)
    public PublicAccountChallengeVerifier altchaPublicAccountChallengeVerifier(
            PublicAccountChallengeProperties properties, Clock publicAccountChallengeClock,
            RedisOps redisOps, ObjectMapper objectMapper) {
        return new AltchaPublicAccountChallengeVerifier(properties, publicAccountChallengeClock,
                redisOps, objectMapper);
    }

    /**
     * 条件阶段使用相同配置模型绑定开关，避免并行默认值或临时属性读取
     *
     * @author zhouxinlei
     * @since 2026-10-23
     */
    public static final class AltchaChallengeEnabled implements Condition {
        /** {@inheritDoc} */
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return Binder.get(context.getEnvironment())
                    .bind("spark.iam.public-account.challenge.altcha", PublicAccountChallengeProperties.class)
                    .orElseGet(PublicAccountChallengeProperties::new).isEnabled();
        }
    }
}
