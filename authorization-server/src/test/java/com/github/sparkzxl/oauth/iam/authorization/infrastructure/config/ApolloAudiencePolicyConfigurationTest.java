package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.server.token.AuthorizationAudiencePolicy;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 受众策略装配测试：协议面未配置时零行为变化；配置后按策略判定。
 */
class ApolloAudiencePolicyConfigurationTest {

    private static final String RESOURCE = "https://api.example.com/orders";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(BindingConfiguration.class, ApolloAudiencePolicyConfiguration.class);

    @Test
    void doesNotRegisterPolicyWhenProtocolPlaneIsNotConfigured() {
        runner.run(context -> assertThat(context).doesNotHaveBean(AuthorizationAudiencePolicy.class));
    }

    @Test
    void requiredResourceRejectsMissingAudience() {
        runner.withPropertyValues("spark.iam.protocol-plane.issuer=https://iam.example.com",
                        "spark.iam.protocol-plane.audience-policy=required-resource")
                .run(context -> {
                    AuthorizationAudiencePolicy policy =
                            context.getBean(AuthorizationAudiencePolicy.class);

                    assertEquals(RESOURCE, policy.resolveAudience(client(), RESOURCE));
                    assertThrows(AuthorizationServerException.class,
                            () -> policy.resolveAudience(client(), null));
                });
    }

    @Test
    void defaultClientFallsBackToClientAudience() {
        runner.withPropertyValues("spark.iam.protocol-plane.issuer=https://iam.example.com",
                        "spark.iam.protocol-plane.audience-policy=default-client")
                .run(context -> {
                    AuthorizationAudiencePolicy policy =
                            context.getBean(AuthorizationAudiencePolicy.class);

                    assertEquals("bff-client", policy.resolveAudience(client(), null));
                    assertEquals(RESOURCE, policy.resolveAudience(client(), RESOURCE));
                });
    }

    @Test
    void passThroughKeepsHistoricalBehaviour() {
        assertEquals(RESOURCE, AuthorizationAudiencePolicy.PASS_THROUGH.resolveAudience(client(), RESOURCE));
        assertNull(AuthorizationAudiencePolicy.PASS_THROUGH.resolveAudience(client(), null),
                "历史行为：未携带 resource 时不写 aud");
        assertFalse(AuthorizationAudiencePolicy.PASS_THROUGH.resolveAudience(client(), RESOURCE).isEmpty());
    }

    private static RegisteredClient client() {
        return RegisteredClient.builder("bff-client")
                .grantTypes(java.util.Collections.singleton(OAuth2Grant.AUTHORIZATION_CODE))
                .resourceIndicators(java.util.Collections.singleton(RESOURCE))
                .build();
    }

    /**
     * 只启用属性绑定：受众策略映射需要真实绑定结果，而不是手工构造的属性对象。
     */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(ApolloProtocolPlaneProperties.class)
    static class BindingConfiguration {
    }
}
