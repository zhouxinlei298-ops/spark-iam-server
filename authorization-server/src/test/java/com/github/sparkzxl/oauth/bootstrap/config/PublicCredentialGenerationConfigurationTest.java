package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.user.CredentialGenerationLookup;
import com.github.sparkzxl.iam.core.user.CredentialGenerationValidator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.*;

/** 显式开关只装配严格校验器，缺少权威查询或配置非法均不得隐式降级。 */
class PublicCredentialGenerationConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PublicCredentialGenerationConfiguration.class);

    @Test
    void defaultDoesNotEnableValidatorEvenWhenLookupExists() {
        runner.withBean(CredentialGenerationLookup.class, () -> (tenant, subject) -> 52L).run(context -> {
            assertThat(context).hasNotFailed().doesNotHaveBean(CredentialGenerationValidator.class);
            assertThat(context.getBean(PublicCredentialGenerationProperties.class).isEnabled()).isFalse();
        });
    }

    @Test
    void enabledRequiresAuthorityAndMalformedSettingFailsStartup() {
        runner.withPropertyValues("spark.iam.public-account.credential-generation.enabled=true")
                .run(context -> assertThat(context).hasFailed());
        runner.withPropertyValues("spark.iam.public-account.credential-generation.enabled=invalid")
                .run(context -> assertThat(context).hasFailed());
        runner.withPropertyValues("spark.iam.public-account.credential-generation.enabled=true")
                .withBean(CredentialGenerationLookup.class, () -> (tenant, subject) -> 52L)
                .run(context -> assertThat(context).hasNotFailed().hasSingleBean(CredentialGenerationValidator.class));
    }
}
