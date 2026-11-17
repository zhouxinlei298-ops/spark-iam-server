package com.github.sparkzxl.oauth.bootstrap.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountChallengeVerifier;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.AltchaPublicAccountChallengeVerifier;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.UnavailablePublicAccountChallengeVerifier;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** 挑战适配器显式开关装配；缺密钥启动失败，默认保持不可用拒绝实现。 */
class PublicAccountChallengeConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PublicAccountChallengeConfiguration.class)
            .withBean("redisOps", RedisOps.class, () -> mock(RedisOps.class))
            .withBean(ObjectMapper.class)
            .withBean(UnavailablePublicAccountChallengeVerifier.class);

    @Test
    void defaultKeepsUnavailableVerifierWithoutPrimary() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(PublicAccountChallengeVerifier.class);
            assertThat(context).doesNotHaveBean(AltchaPublicAccountChallengeVerifier.class);
            assertThat(context.getBean(PublicAccountChallengeVerifier.class))
                    .isInstanceOf(UnavailablePublicAccountChallengeVerifier.class);
            assertThat(context.getBean(PublicAccountChallengeVerifier.class).available()).isFalse();
        });
    }

    @Test
    void enabledWithoutSecretFailsStartup() {
        runner.withPropertyValues("spark.iam.public-account.challenge.altcha.enabled=true")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void enabledWithSecretRegistersPrimaryAltchaVerifier() {
        runner.withPropertyValues(
                        "spark.iam.public-account.challenge.altcha.enabled=true",
                        "spark.iam.public-account.challenge.altcha.secret=unit-test-secret-0123456789abcdef-0123456789")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(AltchaPublicAccountChallengeVerifier.class);
                    assertThat(context.getBean(PublicAccountChallengeVerifier.class))
                            .isInstanceOf(AltchaPublicAccountChallengeVerifier.class);
                    assertThat(context.getBean(PublicAccountChallengeVerifier.class).available()).isTrue();
                });
    }
}
