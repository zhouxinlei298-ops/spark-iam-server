package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.core.IamCoreAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.web.IamAuthorizationServerWebAutoConfiguration;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerEndpointSettings;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerSecurityEndpointContributor;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerSecurityEndpoints;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionPageResolver;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import com.github.sparkzxl.oauth.bootstrap.config.SparkIamWebConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.util.matcher.RequestMatcher;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Apollo协议安全配置测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloProtocolSecurityConfigurationTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    SecurityAutoConfiguration.class,
                    IamCoreAutoConfiguration.class,
                    IamAuthorizationServerAutoConfiguration.class,
                    IamAuthorizationServerWebAutoConfiguration.class))
            .withUserConfiguration(ApolloProtocolSecurityConfiguration.class, TestConfiguration.class)
            .withPropertyValues(
                    "spark-iam.enabled=true",
                    "spark-iam.authorization-server.enabled=true",
                    "spark-iam.web.enabled=true",
                    "spark-iam.authorization-server.issuer=https://iam.example.test")
            .withBean(RegisteredClientRepository.class, () -> clientId -> {
                throw new com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException();
            })
            .withBean(AuthorizationInteractionPageResolver.class, () -> (type, clientId) -> null);

    @Test
    void matchesOnlyIdmAndExplicitApolloPublicEndpoints() {
        AuthorizationServerSecurityEndpointContributor contributor =
                new SparkIamWebConfiguration().apolloAuthorizationInteractionSecurityEndpoints();
        AuthorizationServerSecurityEndpoints endpoints = new AuthorizationServerSecurityEndpoints(
                AuthorizationServerEndpointSettings.defaults(), Collections.singletonList(contributor));
        RequestMatcher matcher = ApolloProtocolSecurityConfiguration.protocolRequestMatcher(endpoints);

        assertTrue(matcher.matches(request("/oauth/authorize")));
        assertTrue(matcher.matches(request("/oauth/token")));
        assertTrue(matcher.matches(request("/.well-known/openid-configuration")));
        assertTrue(matcher.matches(request("/oauth/interactions/mfa/verify")));
        assertTrue(matcher.matches(request("/actuator/health")));
        assertFalse(matcher.matches(request("/admin/users")));
        assertFalse(matcher.matches(request("/password-security")));
    }

    @Test
    void assemblesOnlyOneProtocolChainAndPermitsMatchedRequests() {
        contextRunner.run(context -> {
            FilterChainProxy filterChain = context.getBean(FilterChainProxy.class);

            assertPassesThrough(filterChain, "/oauth/token");
            assertPassesThrough(filterChain, "/oauth/interactions/login");
            assertPassesThrough(filterChain, "/actuator/health");
            assertPassesThrough(filterChain, "/admin/users");
        });
    }

    private void assertPassesThrough(FilterChainProxy filterChain, String path) {
        try {
            AtomicBoolean invoked = new AtomicBoolean();
            MockHttpServletRequest request = request(path);
            MockHttpServletResponse response = new MockHttpServletResponse();
            filterChain.doFilter(request, response, (ignoredRequest, ignoredResponse) -> invoked.set(true));
            assertTrue(invoked.get());
        } catch (Exception exception) {
            throw new AssertionError("Security filter chain rejected " + path, exception);
        }
    }

    private MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        return request;
    }

    /**
     * Test配置。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Configuration
    static class TestConfiguration {

        @Bean
        AuthorizationServerSecurityEndpointContributor apolloInteractionEndpoints() {
            return () -> Collections.singletonList("/oauth/interactions/**");
        }
    }
}
