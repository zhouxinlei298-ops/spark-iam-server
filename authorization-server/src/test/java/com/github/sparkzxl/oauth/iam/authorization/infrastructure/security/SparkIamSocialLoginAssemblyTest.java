package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.context.DefaultOauthContextBinder;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.flow.binding.FlowResolver;
import com.github.sparkzxl.iam.flow.engine.FlowEngine;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidenceStore;
import com.github.sparkzxl.iam.oauth2.client.evidence.InMemoryExternalLoginEvidenceStore;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistrationRepository;
import com.github.sparkzxl.iam.social.SocialLoginRoute;
import com.github.sparkzxl.iam.social.provider.SocialLoginProviderRepository;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.social.IamSocialLoginAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.social.IamSocialLoginRouteAutoConfiguration;
import java.util.Optional;

import com.github.sparkzxl.iam.spring.web.response.IamResponseWriter;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginPolicyQuery;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloSocialInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.SocialCallbackUriFactory;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.AuthorizationSocialProviderFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.service.AuthorizationInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloInteractionContextRunner;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.SsoSessionEffect;
import com.github.sparkzxl.oauth.iam.authorization.interfaces.AuthorizationInteractionController;
import com.github.sparkzxl.oauth.iam.authorization.interfaces.AuthorizationInteractionProductResponseAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * SparkIam社交登录Assembly测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class SparkIamSocialLoginAssemblyTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(IamSocialLoginAutoConfiguration.class,
                    IamSocialLoginRouteAutoConfiguration.class))
            .withBean(ApolloSocialLoginProviderGateway.class,
                    () -> mock(ApolloSocialLoginProviderGateway.class))
            .withBean(ExternalLoginEvidenceStore.class, () -> new InMemoryExternalLoginEvidenceStore())
            .withBean(FlowResolver.class, () -> mock(FlowResolver.class))
            .withBean(FlowEngine.class, () -> mock(FlowEngine.class))
            .withBean(SocialLoginProviderRepository.class, () -> providerId -> Optional.empty());

    @Test
    void createsCoordinatorForApolloGatewayWithoutOAuth2ClientRegistrationRepository() {
        contextRunner.withPropertyValues(
                "spark-iam.enabled=true",
                "spark-iam.social.enabled=true",
                "spark-iam.social.gateway-mode=custom").run(context -> {
            assertThat(context).doesNotHaveBean(OAuth2ClientRegistrationRepository.class);
            assertThat(context).hasSingleBean(SocialLoginRoute.class);
        });
    }

    @Test
    void doesNotCreateCoordinatorWhenSocialLoginIsDisabled() {
        contextRunner.withPropertyValues(
                "spark-iam.enabled=true",
                "spark-iam.social.enabled=false").run(context ->
                assertThat(context).doesNotHaveBean(SocialLoginRoute.class));
    }

    @Test
    void keepsAuthorizationInteractionControllerWhenSocialLoginIsDisabled() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(IamSocialLoginAutoConfiguration.class))
                .withUserConfiguration(AuthorizationInteractionAssembly.class)
                .withPropertyValues(
                        "spark-iam.enabled=true",
                        "spark-iam.social.enabled=false")
                .run(context -> {
                    assertThat(context).hasSingleBean(AuthorizationInteractionController.class);
                    assertThat(context).doesNotHaveBean(ApolloSocialInteractionService.class);
                    assertThat(context).doesNotHaveBean(SocialLoginRoute.class);
                });
    }

    /**
     * 授权交互Assembly。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Configuration(proxyBeanMethods = false)
    @Import({AuthorizationInteractionController.class, ApolloSocialInteractionService.class})
    static class AuthorizationInteractionAssembly {

        @Bean
        AuthorizationInteractionService authorizationInteractionService() {
            return mock(AuthorizationInteractionService.class);
        }

        @Bean
        TenantLoginPolicyQuery applicationLoginPolicyQuery() {
            return mock(TenantLoginPolicyQuery.class);
        }

        @Bean
        AuthorizationSocialProviderFacade authorizationSocialProviderFacade() {
            return mock(AuthorizationSocialProviderFacade.class);
        }

        @Bean
        ApolloUserDetailsService apolloUserDetailsService() {
            return mock(ApolloUserDetailsService.class);
        }

        @Bean
        SocialCallbackUriFactory socialCallbackUriFactory() {
            return mock(SocialCallbackUriFactory.class);
        }

        @Bean
        SsoSessionEffect ssoSessionEffect() {
            return mock(SsoSessionEffect.class);
        }

        @Bean
        OauthContextManager oauthContextManager() {
            return new OauthContextManager(new DefaultOauthContextBinder());
        }

        @Bean
        ApolloInteractionContextRunner interactionContextRunner() {
            return mock(ApolloInteractionContextRunner.class);
        }

        @Bean
        AuthorizationInteractionProductResponseAdapter authorizationInteractionProductResponseAdapter() {
            return new AuthorizationInteractionProductResponseAdapter();
        }
    }
}
