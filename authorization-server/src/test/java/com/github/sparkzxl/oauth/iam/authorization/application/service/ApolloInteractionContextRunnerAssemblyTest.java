package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.context.OauthContextBinder;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.spring.web.server.interaction.InteractionContextRunner;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStore;
import com.github.sparkzxl.oauth.iam.shared.context.InteractionOauthContextResolver;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 宿主交互 Runner 与框架 Runner 必须共存，禁止继续争用同名 Bean。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
class ApolloInteractionContextRunnerAssemblyTest {

    @Test
    void hostRunnerSurvivesFrameworkRunnerWhenBeanOverridingEnabled() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.setAllowBeanDefinitionOverriding(true);
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
                    "assembly-test", Collections.singletonMap("spark-iam.enabled", "true")));
            context.register(FrameworkRunnerConfiguration.class, HostRunnerComponentConfiguration.class);
            context.refresh();

            String[] hostRunnerNames = context.getBeanNamesForType(ApolloInteractionContextRunner.class);
            String[] frameworkRunnerNames = context.getBeanNamesForType(InteractionContextRunner.class);

            assertThat(hostRunnerNames).hasSize(1);
            assertThat(frameworkRunnerNames).hasSize(1);
            assertThat(hostRunnerNames[0]).isNotEqualTo(frameworkRunnerNames[0]);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @Import(ApolloInteractionContextRunner.class)
    static class HostRunnerComponentConfiguration {

        @Bean
        AuthorizationInteractionStore authorizationInteractionStore() {
            return mock(AuthorizationInteractionStore.class);
        }

        @Bean
        InteractionOauthContextResolver interactionOauthContextResolver() {
            return new InteractionOauthContextResolver();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class FrameworkRunnerConfiguration {

        @Bean
        OauthContextManager oauthContextManager() {
            return new OauthContextManager(mock(OauthContextBinder.class));
        }

        @Bean
        InteractionContextRunner interactionContextRunner(OauthContextManager oauthContextManager) {
            return new InteractionContextRunner(oauthContextManager);
        }
    }
}
