package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.core.IamCoreAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.sso.IamSsoAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.web.IamAuthorizationServerWebAutoConfiguration;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionPageResolver;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextSnapshotQuery;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloSsoTenantIsolationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * ApolloSSO租户Isolation配置测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloSsoTenantIsolationConfigurationTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    IamCoreAutoConfiguration.class,
                    IamAuthorizationServerAutoConfiguration.class,
                    IamAuthorizationServerWebAutoConfiguration.class,
                    IamSsoAutoConfiguration.class))
            .withPropertyValues(
                    "spark-iam.enabled=true",
                    "spark-iam.authorization-server.enabled=true",
                    "spark-iam.web.enabled=true",
                    "spark-iam.sso.enabled=true",
                    "spark-iam.authorization-server.issuer=https://iam.example.test")
            .withBean(RegisteredClientRepository.class, () -> clientId -> {
                throw new com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException();
            })
            .withBean(AuthorizationInteractionPageResolver.class, () -> (type, clientId) -> null)
            .withBean(OAuthClientContextSnapshotQuery.class, () -> mock(OAuthClientContextSnapshotQuery.class))
            .withBean(ApolloProtocolPolicyService.class, this::disabledPolicyService)
            .withUserConfiguration(ApolloSsoTenantIsolationConfiguration.class);

    @Test
    void theFilterRegistrationBeanResolvesWithoutANoArgConstructor() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            FilterRegistrationBean<?> registration = context.getBean(
                    "apolloSsoTenantIsolationFilterRegistration", FilterRegistrationBean.class);
            assertThat(registration.getFilter()).isInstanceOf(ApolloSsoTenantIsolationFilter.class);
        });
    }

    private ApolloProtocolPolicyService disabledPolicyService() {
        return new ApolloProtocolPolicyService(
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties(),
                request -> ProtocolPolicyDecision.allow());
    }
}
