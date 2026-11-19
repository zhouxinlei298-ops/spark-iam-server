package com.github.sparkzxl.oauth.administration.platform.infrastructure.config;

import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 揭示调用方登记装配测试。
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
class RevealCallerConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(RevealCallerConfiguration.class);

    @Test
    void registersServerSideDirectConsumerByDefault() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(RevealCallerRegistry.class);
            RevealCallerRegistry registry = context.getBean(RevealCallerRegistry.class);
            assertThat(registry.isRegistered("apollo-iam-server-dubbo")).isTrue();
            assertThat(registry.isRegistered(RevealCallerProvider.IN_PROCESS_CALLER)).isTrue();
            assertThat(registry.isRegistered("apollo-auth-server")).isFalse();
        });
    }

    @Test
    void bindsConfiguredRegisteredCallers() {
        runner.withPropertyValues("spark.iam.administration.reveal.registered-callers[0]=custom-caller")
                .run(context -> {
                    RevealCallerRegistry registry = context.getBean(RevealCallerRegistry.class);
                    assertThat(registry.isRegistered("custom-caller")).isTrue();
                    assertThat(registry.isRegistered("apollo-iam-server-dubbo")).isFalse();
                    assertThat(registry.isRegistered(RevealCallerProvider.IN_PROCESS_CALLER)).isTrue();
                });
    }

    @Test
    void userDefinedRegistryWinsOverDefault() {
        RevealCallerRegistry custom = caller -> "only-this-caller".equals(caller);

        runner.withBean(RevealCallerRegistry.class, () -> custom)
                .run(context -> assertThat(context.getBean(RevealCallerRegistry.class)).isSameAs(custom));
    }
}
