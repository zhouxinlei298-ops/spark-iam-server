package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.context.DefaultOauthContextBinder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.context.OauthContextResolver;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import com.github.sparkzxl.iam.server.client.ExecutionScopedRegisteredClientRepository;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.metadata.DiscoveryScopeProvider;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.core.IamCoreAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.flow.AuthorizationServerFlowAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.flow.FlowEngineAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerAutoConfiguration;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.web.IamAuthorizationServerWebAutoConfiguration;
import com.github.sparkzxl.iam.spring.web.failure.IamProtocolFailureBoundaryFilter;
import com.github.sparkzxl.iam.spring.web.failure.IamWebResponseContract;
import com.github.sparkzxl.iam.spring.web.failure.ProtocolEndpointFailureContextResolver;
import com.github.sparkzxl.iam.spring.web.server.client.ClientAuthenticationTransport;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;
import com.github.sparkzxl.iam.spring.web.server.context.OAuth2ContextAttributeFilter;
import com.github.sparkzxl.iam.spring.web.server.context.ProtocolEndpointOauthContextResolver;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionPageResolver;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionResponse;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionService;
import com.github.sparkzxl.iam.spring.web.server.mvc.DiscoveryEndpointController;
import com.github.sparkzxl.iam.spring.web.server.mvc.JwkSetEndpointController;
import com.github.sparkzxl.iam.spring.web.server.mvc.OAuth2TokenEndpointController;
import java.net.URI;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextSnapshotQuery;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.AuthorizationInteractionFailureConfiguration;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * SparkIam授权ServerAssembly测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class SparkIamAuthorizationServerAssemblyTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    IamCoreAutoConfiguration.class,
                    IamAuthorizationServerAutoConfiguration.class,
                    FlowEngineAutoConfiguration.class,
                    AuthorizationServerFlowAutoConfiguration.class,
                    IamAuthorizationServerWebAutoConfiguration.class))
            .withPropertyValues(
                    "spark-iam.enabled=true",
                    "spark-iam.flow.enabled=true",
                    "spark-iam.authorization-server.enabled=true",
                    "spark-iam.web.enabled=true",
                    "spark-iam.authorization-server.issuer=https://iam.example.test")
            .withBean(RequestMappingHandlerMapping.class, RequestMappingHandlerMapping::new)
            .withBean(RegisteredClientRepository.class, () -> clientId -> {
                throw new com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException();
            })
            .withBean(AuthorizationInteractionPageResolver.class,
                    () -> (type, request) -> URI.create("https://console.example.test/tenant/master/auth/"
                            + type.value().replace("_required", "")));

    @Test
    void registersSparkIamProtocolMvcEndpointsAtOAuthEndpoints() {
        contextRunner.run(context -> {
            RequestMappingHandlerMapping handlerMapping = context.getBean(RequestMappingHandlerMapping.class);

            assertTrue(context.containsBean("authorizationServerMvcEndpointRegistrar"));
            assertTrue(hasMvcMapping(handlerMapping, "/oauth/authorize", RequestMethod.GET));
            assertTrue(hasMvcMapping(handlerMapping, "/oauth/token", RequestMethod.POST));
            assertTrue(hasMvcMapping(handlerMapping, "/.well-known/openid-configuration", RequestMethod.GET));
            assertTrue(hasMvcMapping(handlerMapping, "/.well-known/jwks.json", RequestMethod.GET));
        });
    }

    @Test
    void registersProtocolFailureBoundaryAndHostInteractionContractRoute() {
        contextRunner.withUserConfiguration(AuthorizationInteractionFailureConfiguration.class).run(context -> {
            FilterRegistrationBean<?> registration = context.getBean(
                    "iamProtocolFailureBoundaryFilterRegistration", FilterRegistrationBean.class);

            assertInstanceOf(IamProtocolFailureBoundaryFilter.class, registration.getFilter());
            assertTrue(registration.getUrlPatterns().contains("/*"));
            assertEquals(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 19, registration.getOrder());
            assertEquals(IamWebResponseContract.INTERACTION,
                    context.getBean(ProtocolEndpointFailureContextResolver.class)
                            .resolveContract("/oauth/interactions/interaction-1/resume"));
        });
    }

    /**
     * 架构守卫：宿主提供的注册客户端仓储必须被框架包装为执行域装饰器。
     *
     * <p>同一次请求内授权端点、交互恢复、Flow 任务与宿主 SPI 会各自解析同一 clientId；复用必须由框架在
     * 装配阶段统一提供，业务侧无需（也无法漏掉）任何缓存接入代码。</p>
     *
     * <p>同时守卫执行域过滤器的注册与顺序：过滤器未注册（例如条件注解被同配置类中更早的
     * FilterRegistrationBean 匹配掉）或顺序晚于任何解析客户端的过滤器时，装饰器都不会命中，
     * 复用会静默失效。</p>
     */
    @Test
    void wrapsHostRepositoryAndRegistersOutermostExecutionScopeFilter() {
        contextRunner.run(context -> {
            assertInstanceOf(ExecutionScopedRegisteredClientRepository.class,
                    context.getBean(RegisteredClientRepository.class));

            FilterRegistrationBean<?> scope = context.getBean("registeredClientExecutionScopeFilterRegistration",
                    FilterRegistrationBean.class);
            assertEquals(org.springframework.core.Ordered.HIGHEST_PRECEDENCE, scope.getOrder());
            assertTrue(scope.getUrlPatterns().contains("/*"));
            for (Map.Entry<String, FilterRegistrationBean> entry
                    : context.getBeansOfType(FilterRegistrationBean.class).entrySet()) {
                if ("registeredClientExecutionScopeFilterRegistration".equals(entry.getKey())) {
                    continue;
                }
                assertTrue(scope.getOrder() <= entry.getValue().getOrder(),
                        "执行域必须早于过滤器 " + entry.getKey() + "，否则该过滤器内的客户端解析不会进入请求域");
            }
        });
    }

    @Test
    void registersTheSparkAuthorizationContextFilterFromTheApolloClientContextSource() {
        contextRunner
                .withBean(OAuthClientContextSnapshotQuery.class, () -> mock(OAuthClientContextSnapshotQuery.class))
                .withBean(OauthContextManager.class,
                        () -> new OauthContextManager(new DefaultOauthContextBinder()))
                .withBean(ApolloProtocolPolicyService.class, this::disabledPolicyService)
                .withUserConfiguration(ApolloClientContextSourceConfiguration.class)
                .run(context -> {
                    FilterRegistrationBean<?> registration = context.getBean(
                            "oAuth2ContextAttributeFilterRegistration", FilterRegistrationBean.class);

                    // 绑定覆盖全部协议端点（token/introspect/revoke 等）；是否绑定由框架端点范围 + 宿主端口决定。
                    assertTrue(registration.getUrlPatterns().contains("/*"));
                    assertEquals(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 21, registration.getOrder());
                    assertInstanceOf(OAuth2ContextAttributeFilter.class, registration.getFilter());
                    assertEquals(1, context.getBeansOfType(OauthContextResolver.class).size(),
                            "protocol boundary must expose exactly one OauthContextResolver bean");
                    assertInstanceOf(ProtocolEndpointOauthContextResolver.class,
                            context.getBean(OauthContextResolver.class));
                });
    }

    /**
     * 端到端装配证明：注册到 {@code /*} 的协议过滤器真的把请求交给框架协议端点解析器 + Apollo 的最小端口——
     * {@code /oauth/token} 绑定上下文，交互/后台路径不绑定（由各自的绑定入口负责）。
     */
    @Test
    void protocolBoundaryFilterBindsThroughApolloClientContextSource() {
        OAuthClientContextSnapshotQuery snapshotQuery = mock(OAuthClientContextSnapshotQuery.class);
        when(snapshotQuery.findByClientId(ApplicationId.of("client-a")))
                .thenReturn(new OAuthClientContextSnapshot(ApplicationId.of("client-a"),
                        TenantId.of("tenant-a")));
        contextRunner
                .withBean(OAuthClientContextSnapshotQuery.class, () -> snapshotQuery)
                .withBean(OauthContextManager.class,
                        () -> new OauthContextManager(new DefaultOauthContextBinder()))
                .withBean(ApolloProtocolPolicyService.class, this::disabledPolicyService)
                .withUserConfiguration(ApolloClientContextSourceConfiguration.class)
                .run(context -> {
                    javax.servlet.Filter filter = context.getBean(OAuth2ContextAttributeFilter.class);

                    MockHttpServletRequest tokenRequest = new MockHttpServletRequest("POST", "/oauth/token");
                    tokenRequest.addParameter("client_id", "client-a");
                    AtomicReference<OauthContext> boundForToken = new AtomicReference<>();
                    filter.doFilter(tokenRequest, new MockHttpServletResponse(),
                            (request, response) -> boundForToken.set(OauthContextHolder.current().orElse(null)));

                    assertNotNull(boundForToken.get(), "/oauth/token must be bound at the request boundary");
                    assertEquals("tenant-a",
                            boundForToken.get().attribute(ApolloOauthContextBinder.TENANT_ID_KEY));
                    assertFalse(OauthContextHolder.current().isPresent(),
                            "the context scope must be closed after the request");

                    MockHttpServletRequest interactionRequest =
                            new MockHttpServletRequest("GET", "/oauth/interactions/interaction-1");
                    interactionRequest.addParameter("client_id", "client-a");
                    AtomicReference<OauthContext> boundForInteraction = new AtomicReference<>();
                    filter.doFilter(interactionRequest, new MockHttpServletResponse(),
                            (request, response) ->
                                    boundForInteraction.set(OauthContextHolder.current().orElse(null)));

                    assertNull(boundForInteraction.get(),
                            "interaction endpoints are bound by the interaction layer, not the protocol filter");
                    verify(snapshotQuery, times(1)).findByClientId(ApplicationId.of("client-a"));
                });
    }

    /**
     * 反向证明：Apollo 声明了自定义 Binder（需要请求级上下文语义），一旦既没有最小端口
     * {@code OauthClientContextSource} 也没有自定义 resolver，框架的启动期自检会直接 fail-fast，
     * 而不是让协议端点静默地在无上下文情况下运行。
     */
    @Test
    void apolloStartupFailsFastWhenTheClientContextSourceIsMissing() {
        contextRunner
                .withBean(com.github.sparkzxl.iam.core.context.OauthContextBinder.class,
                        ApolloOauthContextBinder::new)
                .withBean(OauthContextManager.class,
                        () -> new OauthContextManager(new ApolloOauthContextBinder()))
                .withBean(OAuthClientContextSnapshotQuery.class, () -> mock(OAuthClientContextSnapshotQuery.class))
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasStackTraceContaining("no OauthContextResolver<HttpServletRequest> bean is visible");
                });
    }

    @Test
    void enabledAssemblyServesDiscoveryAndPublicJwks() {
        contextRunner.run(context -> {
            MockHttpServletRequest request = request("/.well-known/openid-configuration");
            request.setScheme("https");
            request.setServerName("iam.example.test");
            request.setServerPort(443);
            Map<String, Object> discovery = context.getBean(DiscoveryEndpointController.class)
                    .discovery(request).getBody();
            assertEquals("https://iam.example.test", discovery.get("issuer"));
            assertEquals("https://iam.example.test/.well-known/jwks.json", discovery.get("jwks_uri"));

            Map<String, Object> jwks = context.getBean(JwkSetEndpointController.class).jwks().getBody();
            Map<?, ?> key = firstJwk(jwks);
            assertEquals("RSA", key.get("kty"));
            assertFalse(key.containsKey("d"));
            assertFalse(key.containsKey("p"));
            assertFalse(key.containsKey("q"));
        });
    }

    @Test
    void discoveryScopesReflectDiscoveryScopeProvider() {
        DiscoveryScopeProvider provider =
                () -> new LinkedHashSet<>(Arrays.asList("openid", "custom_scope"));
        contextRunner
                .withBean(DiscoveryScopeProvider.class, () -> provider)
                .run(context -> {
                    Map<String, Object> discovery = context.getBean(DiscoveryEndpointController.class)
                            .discovery(request("/.well-known/openid-configuration")).getBody();
                    @SuppressWarnings("unchecked")
                    List<String> scopesSupported = (List<String>) discovery.get("scopes_supported");
                    assertTrue(scopesSupported.contains("openid"));
                    assertTrue(scopesSupported.contains("custom_scope"));
                });
    }

    @Test
    void enabledAssemblyRejectsGetTokenRequest() {
        contextRunner.run(context -> {
            RequestMappingHandlerMapping handlerMapping = context.getBean(RequestMappingHandlerMapping.class);

            assertTrue(hasMvcMapping(handlerMapping, "/oauth/token", RequestMethod.POST));
            assertFalse(hasMvcMapping(handlerMapping, "/oauth/token", RequestMethod.GET));
            assertNotNull(context.getBean(OAuth2TokenEndpointController.class));
        });
    }

    @Test
    void authorizationInteractionsUseTrustedTenantPagesInsteadOfStaticOauthPages() {
        contextRunner.run(context -> {
            AuthorizationInteractionService service = context.getBean(AuthorizationInteractionService.class);
            MockHttpServletRequest request = request("/oauth/authorize");
            request.addParameter("client_id", "master-bff");

            AuthorizationInteractionResponse login = service.loginRequired(request);
            AuthorizationInteractionResponse consent = service.consentRequired(request);

            assertEquals(URI.create("https://console.example.test/tenant/master/auth/login"), login.location());
            assertEquals(URI.create("https://console.example.test/tenant/master/auth/consent"), consent.location());
            assertTrue(login.external());
            assertTrue(consent.external());
        });
    }

    @Test
    void enablesPublicPkceAndConfidentialClientAuthenticationTransports() {
        contextRunner.withPropertyValues(
                        "spark-iam.authorization-server.client-authentication-methods[0]=none",
                        "spark-iam.authorization-server.client-authentication-methods[1]=client-secret-post")
                .run(context -> {
                    AuthorizationServerWebSettings settings = context.getBean(AuthorizationServerWebSettings.class);

                    assertTrue(settings.clientAuthenticationTransports()
                            .contains(ClientAuthenticationTransport.NONE));
                    assertTrue(settings.clientAuthenticationTransports()
                            .contains(ClientAuthenticationTransport.CLIENT_SECRET_POST));
                });
    }


    private MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        return request;
    }

    private boolean hasMvcMapping(RequestMappingHandlerMapping handlerMapping, String path, RequestMethod method) {
        return handlerMapping.getHandlerMethods().keySet().stream().anyMatch(mapping ->
                mapping.getPatternsCondition().getPatterns().contains(path)
                        && mapping.getMethodsCondition().getMethods().contains(method));
    }

    private com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService disabledPolicyService() {
        return new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService(
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties(),
                request -> com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision.allow());
    }

    @SuppressWarnings("unchecked")
    private Map<?, ?> firstJwk(Map<String, Object> jwks) {
        Object keys = jwks.get("keys");
        assertInstanceOf(List.class, keys);
        List<?> keyList = (List<?>) keys;
        assertFalse(keyList.isEmpty());
        assertInstanceOf(Map.class, keyList.get(0));
        return (Map<?, ?>) keyList.get(0);
    }

    /**
     * 以 Apollo 的真实最小实现装配端口（生产由组件扫描提供，测试中显式声明）。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Configuration
    static class ApolloClientContextSourceConfiguration {

        @Bean
        com.github.sparkzxl.iam.spring.web.server.client.OauthClientContextSource apolloClientContextSource(
                OAuthClientContextSnapshotQuery clientContextSnapshotQuery) {
            return new com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloClientContextSource(
                    clientContextSnapshotQuery);
        }
    }
}
