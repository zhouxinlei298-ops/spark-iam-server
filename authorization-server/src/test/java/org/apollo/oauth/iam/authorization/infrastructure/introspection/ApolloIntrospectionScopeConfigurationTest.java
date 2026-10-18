package org.apollo.oauth.iam.authorization.infrastructure.introspection;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.revocation.TokenIntrospectionScopePolicy;
import com.github.sparkzxl.iam.server.revocation.TokenIntrospectionFieldContributor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 内省范围策略开关测试：关闭时零行为变化，开启时注册策略 Bean。
 */
class ApolloIntrospectionScopeConfigurationTest {

    private final RegisteredClientRepository clientRepository = clientId -> {
        throw new RegisteredClientNotFoundException();
    };

    @Test
    void doesNotRegisterScopePolicyWhenDisabled() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(TokenIntrospectionScopePolicy.class);
            assertThat(context).doesNotHaveBean(TokenIntrospectionFieldContributor.class);
        });
    }

    @Test
    void registersTenantScopePolicyWhenEnabled() {
        runner()
                .withPropertyValues(
                        "iam.introspection.scope.enabled=true",
                        "iam.introspection.scope.trusted-callers=apollo-iam-server-introspect")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(TokenIntrospectionScopePolicy.class);
                    assertThat(context.getBean(TokenIntrospectionScopePolicy.class))
                            .isInstanceOf(ApolloTenantIntrospectionScopePolicy.class);
                    assertThat(context).hasSingleBean(TokenIntrospectionFieldContributor.class);
                    assertThat(context.getBean(TokenIntrospectionFieldContributor.class))
                            .isInstanceOf(ApolloIntrospectionFieldContributor.class);
                });
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(ApolloIntrospectionScopeConfiguration.class)
                .withBean(RegisteredClientRepository.class, () -> clientRepository)
                .withBean(RedisOps.class, () -> mock(RedisOps.class));
    }
}
