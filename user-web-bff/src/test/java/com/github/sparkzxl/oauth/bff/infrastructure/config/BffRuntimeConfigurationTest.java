package com.github.sparkzxl.oauth.bff.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.bff.BffCookiePolicy;
import com.github.sparkzxl.iam.bff.BffCsrfTokenService;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.oauth2.client.extension.OAuth2ConverterFactory;
import com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParClient;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import com.github.sparkzxl.iam.spring.web.bff.BffCookieWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.UUID;
import com.github.sparkzxl.oauth.bff.application.service.BffService;
import com.github.sparkzxl.oauth.bff.application.service.BffTokenApplicationService;
import com.github.sparkzxl.oauth.bff.infrastructure.api.BffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.api.RestTemplateBffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.BffSecurityAuditProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.BffTenantSwitchSecurityAuditIngress;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.RestTemplateBffTenantSwitchSecurityAuditIngress;
import com.github.sparkzxl.oauth.bff.infrastructure.context.BffCorrelationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionCookieService;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffTokenRevocation;
import com.github.sparkzxl.oauth.bff.infrastructure.security.InMemoryBffSessionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.RestTemplateBffTokenRevocation;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import com.github.sparkzxl.oauth.sharedkernel.storage.StorageMode;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * BFFRuntime配置测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
class BffRuntimeConfigurationTest {

    private final BffRuntimeConfiguration configuration = new BffRuntimeConfiguration();

    @Test
    void createsBffOwnedRuntimeComponents() {
        BffProperties properties = new BffProperties();
        properties.setEnabled(true);
        properties.setStorageMode(StorageMode.MEMORY);

        assertInstanceOf(InMemoryBffSessionStore.class, configuration.bffSessionStore(properties,
                mock(ObjectProvider.class), mock(ObjectProvider.class), mock(ObjectProvider.class),
                mock(ObjectProvider.class)));
        assertInstanceOf(BffSessionCookieService.class,
                configuration.bffSessionCookieService(properties, null, null));
    }

    /**
     * PAR 客户端必须经框架工厂入口创建，不得回退为直接实例化 B 类实现。
     *
     * <p>断言四点：bean 方法签名要求注入 {@code ObjectProvider<OAuth2ConverterFactory>}（回退为无参方法会编译失败）；
     * 容器提供 factory 时使用注入 factory 的 PAR 请求/响应 converter；宿主自有受限出站 RestTemplate 仍被使用；
     * 仅启用 BFF 未启用 OAuth2 自动配置时回退 {@link OAuth2ConverterFactory#standard()} 正常装配。</p>
     *
     * @throws Exception 反射读取内部字段失败时抛出
     */
    @Test
    @SuppressWarnings("unchecked")
    void createsParClientThroughFrameworkFactory() throws Exception {
        Method factoryMethod = BffRuntimeConfiguration.class.getMethod("bffParClient", ObjectProvider.class);
        assertNotNull(factoryMethod);

        OAuth2ConverterFactory converterFactory = OAuth2ConverterFactory.standard();
        ObjectProvider<OAuth2ConverterFactory> presentProvider = Mockito.mock(ObjectProvider.class);
        Mockito.when(presentProvider.getIfAvailable(Mockito.any())).thenReturn(converterFactory);
        OAuth2ParClient parClient = configuration.bffParClient(presentProvider);
        assertNotNull(parClient);

        Field requestConverterField = parClient.getClass().getDeclaredField("requestEntityConverter");
        requestConverterField.setAccessible(true);
        Field responseConverterField = parClient.getClass().getDeclaredField("responseConverter");
        responseConverterField.setAccessible(true);
        Field restOperationsField = parClient.getClass().getDeclaredField("restOperations");
        restOperationsField.setAccessible(true);

        assertEquals(converterFactory.parRequestEntityConverter().getClass(),
                requestConverterField.get(parClient).getClass());
        assertEquals(converterFactory.parResponseConverter().getClass(),
                responseConverterField.get(parClient).getClass());
        assertNotNull(restOperationsField.get(parClient), "宿主受限出站 RestTemplate 必须仍然生效");

        ObjectProvider<OAuth2ConverterFactory> emptyProvider = Mockito.mock(ObjectProvider.class);
        Mockito.when(emptyProvider.getIfAvailable(Mockito.any()))
                .thenAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(0)).get());
        OAuth2ParClient fallbackClient = configuration.bffParClient(emptyProvider);
        assertNotNull(fallbackClient);
        assertEquals(converterFactory.parRequestEntityConverter().getClass(),
                requestConverterField.get(fallbackClient).getClass());
        assertEquals(converterFactory.parResponseConverter().getClass(),
                responseConverterField.get(fallbackClient).getClass());
    }

    @Test
    void leavesDefaultRuntimeBeansOverridableByTheHost() throws Exception {
        assertMissingBeanType("bffSessionStore", BffProperties.class,
                org.springframework.beans.factory.ObjectProvider.class,
                org.springframework.beans.factory.ObjectProvider.class,
                org.springframework.beans.factory.ObjectProvider.class,
                org.springframework.beans.factory.ObjectProvider.class);
        assertNotNull(method("bffSessionCookieService", BffProperties.class,
                BffCookiePolicy.class, BffCookieWriter.class)
                .getAnnotation(ConditionalOnMissingBean.class));
        ConditionalOnMissingBean tokenRevocationCondition = method("bffTokenRevocation", BffProperties.class,
                com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository.class)
                .getAnnotation(ConditionalOnMissingBean.class);
        assertNotNull(tokenRevocationCondition);
        assertArrayEquals(new Class<?>[]{BffTokenRevocation.class}, tokenRevocationCondition.value());
    }

    @Test
    void createsAdministrationApiClientFromTheDeploymentContract() {
        assertNotNull(configuration.bffAdminApiClient(deploymentContract(), new ObjectMapper(),
                com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.bff("config-test"), new RestTemplate()));
    }

    @Test
    void boundsOutboundTimeoutsForAdministrationApiAndTokenRevocation() throws Exception {
        // 默认 RestTemplate 无连接/读取超时：授权服务器或管理面挂住会占死调用线程（撤销发生在同步路径上）。
        BffAdminApiClient adminApiClient = configuration.bffAdminApiClient(deploymentContract(),
                new ObjectMapper(), com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.bff("config-test"), new RestTemplate());
        assertBoundedOutboundTimeouts(outboundRestTemplate(adminApiClient));

        BffProperties properties = new BffProperties();
        BffTokenRevocation tokenRevocation = configuration.bffTokenRevocation(properties,
                mock(OidcClientRegistrationRepository.class));
        Field restOperationsField = RestTemplateBffTokenRevocation.class.getDeclaredField("restOperations");
        restOperationsField.setAccessible(true);
        assertBoundedOutboundTimeouts((RestTemplate) restOperationsField.get(tokenRevocation));
    }

    @Test
    void forwardsBffAdminRoutesOverHttpToTheConfiguredAdministrationApi() throws Exception {
        BffAdminApiClient adminApiClient = configuration.bffAdminApiClient(deploymentContract(), new ObjectMapper(),
                com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.bff("config-test"), new RestTemplate());
        assertInstanceOf(RestTemplateBffAdminApiClient.class, adminApiClient);
        RestTemplate restTemplate = outboundRestTemplate(adminApiClient);
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo("http://127.0.0.1:8701/admin/personal/info"))
                .andExpect(MockRestRequestMatchers.method(HttpMethod.GET))
                .andExpect(MockRestRequestMatchers.header(HttpHeaders.AUTHORIZATION, "Bearer access-token"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        ResponseEntity<?> response = adminApiClient.forward(HttpMethod.GET, "/admin/personal/info", null,
                new HttpHeaders(), new byte[0], bffSession());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        server.verify();
    }

    @Test
    void keepsTheAdministrationAccessPortOutOfHostOverrides() throws Exception {
        assertNull(method("bffAdminApiClient", com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract.class,
                        ObjectMapper.class, com.github.sparkzxl.security.keyring.api.BffTenantContextSigner.class,
                        RestTemplate.class)
                .getAnnotation(ConditionalOnMissingBean.class));
    }

    private static com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract deploymentContract() {
        return new com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract("https://console.example.com",
                "http://127.0.0.1:8701", "https://console.example.com/api");
    }

    @Test
    void configuredRestTemplateReadsDownloadResponsesAsRawBytes() throws Exception {
        Method configuredRestTemplate = method("configuredRestTemplate", ObjectMapper.class);
        configuredRestTemplate.setAccessible(true);
        RestTemplate restTemplate = (RestTemplate) configuredRestTemplate.invoke(configuration, new ObjectMapper());
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        byte[] csv = "tenant-id,subject-id\r\n".getBytes(StandardCharsets.UTF_8);
        MediaType contentType = new MediaType("text", "csv", StandardCharsets.UTF_8);
        server.expect(requestTo("https://admin.example.test/admin/export"))
                .andRespond(withSuccess(csv, contentType));
        org.springframework.http.ResponseEntity<byte[]> response = restTemplate.exchange(
                URI.create("https://admin.example.test/admin/export"), HttpMethod.GET,
                new org.springframework.http.HttpEntity<>(new HttpHeaders()), byte[].class);

        assertArrayEquals(csv, response.getBody());
        assertEquals(contentType, response.getHeaders().getContentType());
        server.verify();
    }

    @Test
    void rejectsNonPositiveBffSessionTtl() {
        BffProperties properties = new BffProperties();
        properties.setSessionTtl(Duration.ZERO);

        assertThrows(IllegalStateException.class,
                () -> configuration.bffSessionCookieService(properties, null, null));
    }

    @Test
    void requiresRedisDependenciesForRedisStorage() {
        BffProperties properties = new BffProperties();
        properties.setStorageMode(StorageMode.REDIS);

        assertThrows(IllegalStateException.class, () -> configuration.bffSessionStore(properties,
                mock(ObjectProvider.class), mock(ObjectProvider.class), mock(ObjectProvider.class),
                mock(ObjectProvider.class)));
    }

    @Test
    void bindsStorageModeToTheSharedEnum() {
        BffProperties properties = Binder.get(new MockEnvironment()
                        .withProperty("spark-iam.bff.storage-mode", "memory"))
                .bind("spark-iam.bff", Bindable.of(BffProperties.class))
                .orElseThrow(IllegalStateException::new);

        assertEquals(StorageMode.MEMORY, properties.getStorageMode());
    }

    /**
     * 迁移要求：宿主 BFF 的枚举绑定只接受 {@code memory}。
     *
     * <p>框架解析器仍兼容旧值 {@code in-memory}，但 BFF 属性是强类型枚举绑定，旧值必须在启动期
     * 显式失败，不能静默按默认值启动。</p>
     */
    @Test
    void legacyInMemoryStorageModeFailsAtHostEnumBinding() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spark-iam.bff.storage-mode", "in-memory");

        assertThrows(BindException.class,
                () -> Binder.get(environment)
                        .bind("spark-iam.bff", Bindable.of(BffProperties.class))
                        .get());
    }

    /** 未知存储模式同样必须在绑定期失败，而不是回落到默认 Redis 或内存。 */
    @Test
    void unknownStorageModeFailsAtHostEnumBinding() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spark-iam.bff.storage-mode", "database");

        assertThrows(BindException.class,
                () -> Binder.get(environment)
                        .bind("spark-iam.bff", Bindable.of(BffProperties.class))
                        .get());
    }

    @Test
    void disablesTenantSwitchSecurityAuditByDefaultAndRequiresCompleteEnabledConfiguration() throws Exception {
        BffSecurityAuditProperties properties = new BffSecurityAuditProperties();

        assertFalse(properties.isEnabled());
        ConditionalOnProperty condition = method("bffTenantSwitchSecurityAuditIngress", BffSecurityAuditProperties.class)
                .getAnnotation(ConditionalOnProperty.class);
        assertNotNull(condition);
        assertEquals("true", condition.havingValue());
        assertFalse(condition.matchIfMissing());
        assertThrows(IllegalStateException.class, () -> configuration.bffTenantSwitchSecurityAuditIngress(properties));

        properties.setIngressUri(URI.create("http://audit.example.test/internal/security-audit/events"));
        assertThrows(IllegalStateException.class, () -> configuration.bffTenantSwitchSecurityAuditIngress(properties));

        properties.setIngressUri(URI.create("http://127.0.0.1:9088/internal/security-audit/events"));
        properties.setServiceToken(UUID.randomUUID().toString());
        properties.setIdempotencyKeySecret(UUID.randomUUID().toString());
        BffTenantSwitchSecurityAuditIngress ingress = configuration.bffTenantSwitchSecurityAuditIngress(properties);

        assertInstanceOf(RestTemplateBffTenantSwitchSecurityAuditIngress.class, ingress);
        assertBffAuditTimeout(ingress, 2000, 5000);
    }

    @Test
    void rejectsOutOfRangeBffAuditIngressTimeouts() throws Exception {
        BffSecurityAuditProperties properties = validAuditProperties();
        properties.setConnectTimeout(null);
        assertAuditTimeoutIsRejected(properties);

        properties = validAuditProperties();
        properties.setConnectTimeout(Duration.ZERO);
        assertAuditTimeoutIsRejected(properties);

        properties = validAuditProperties();
        properties.setConnectTimeout(Duration.ofMillis(Integer.MAX_VALUE + 1L));
        assertAuditTimeoutIsRejected(properties);

        properties = validAuditProperties();
        properties.setConnectTimeout(Duration.ofSeconds(Long.MAX_VALUE));
        assertAuditTimeoutIsRejected(properties);

        properties = validAuditProperties();
        properties.setReadTimeout(null);
        assertAuditTimeoutIsRejected(properties);

        properties = validAuditProperties();
        properties.setReadTimeout(Duration.ZERO);
        assertAuditTimeoutIsRejected(properties);

        properties = validAuditProperties();
        properties.setReadTimeout(Duration.ofMillis(Integer.MAX_VALUE + 1L));
        assertAuditTimeoutIsRejected(properties);

        properties = validAuditProperties();
        properties.setReadTimeout(Duration.ofSeconds(Long.MAX_VALUE));
        assertAuditTimeoutIsRejected(properties);
    }

    @Test
    void protectsTenantContextWithTheBffAuthenticationFilter() {
        BffProperties properties = new BffProperties();
        @SuppressWarnings("unchecked")
        ObjectProvider<com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener> listenerProvider =
                mock(ObjectProvider.class);
        FilterRegistrationBean<?> registration = configuration.sparkoWebBffAuthenticationFilter(
                mock(BffSessionStore.class),
                new BffSessionCookieService(properties, null, null), listenerProvider,
                mock(BffTokenApplicationService.class), new BffCsrfTokenService());

        assertTrue(registration.getUrlPatterns().contains("/bff/change-tenant"));
        assertTrue(registration.getUrlPatterns().contains("/bff/me/*"),
                "自服务代理 /bff/me/* 必须由 BFF 认证过滤器（会话 + CSRF）保护");
        assertEquals(Ordered.HIGHEST_PRECEDENCE + 1, registration.getOrder());
    }

    @Test
    void registersCorrelationBeforeAuthenticationForEveryBffRoute() {
        FilterRegistrationBean<BffCorrelationFilter> correlation = configuration.bffCorrelationFilter();

        assertTrue(correlation.getUrlPatterns().contains("/bff/*"));
        assertEquals(Ordered.HIGHEST_PRECEDENCE, correlation.getOrder());
    }

    private void assertMissingBeanType(String methodName, Class<?>... parameterTypes) throws Exception {
        ConditionalOnMissingBean condition = method(methodName, parameterTypes)
                .getAnnotation(ConditionalOnMissingBean.class);
        assertNotNull(condition);
        assertArrayEquals(new Class<?>[]{BffSessionStore.class}, condition.value());
    }

    private RestTemplate outboundRestTemplate(BffAdminApiClient adminApiClient) throws Exception {
        Field restTemplateField = RestTemplateBffAdminApiClient.class.getDeclaredField("restTemplate");
        restTemplateField.setAccessible(true);
        return (RestTemplate) restTemplateField.get(adminApiClient);
    }

    private BffSession bffSession() {
        IdentityPrincipal principal = new IdentityPrincipal("subject-1", "alice", "Alice",
                "alice@example.test", null, Collections.emptyMap());
        Instant expiresAt = Instant.now().plusSeconds(60);
        return new BffSession("session-1",
                new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(), Collections.emptyMap()),
                OauthConstant.APP_ID_MASTER, "csrf", "access-token", "refresh-token", "Bearer",
                expiresAt, Collections.emptySet(), expiresAt, null);
    }

    private Method method(String methodName, Class<?>... parameterTypes) throws Exception {
        return BffRuntimeConfiguration.class.getDeclaredMethod(methodName, parameterTypes);
    }

    private BffSecurityAuditProperties validAuditProperties() {
        BffSecurityAuditProperties properties = new BffSecurityAuditProperties();
        properties.setIngressUri(URI.create("http://127.0.0.1:9088/internal/security-audit/events"));
        properties.setServiceToken(UUID.randomUUID().toString());
        properties.setIdempotencyKeySecret(UUID.randomUUID().toString());
        return properties;
    }

    private void assertAuditTimeoutIsRejected(BffSecurityAuditProperties properties) {
        assertThrows(IllegalStateException.class,
                () -> configuration.bffTenantSwitchSecurityAuditIngress(properties));
    }

    private static void assertBffAuditTimeout(BffTenantSwitchSecurityAuditIngress ingress,
                                              int expectedConnectTimeout, int expectedReadTimeout)
            throws Exception {
        Field restTemplateField = RestTemplateBffTenantSwitchSecurityAuditIngress.class
                .getDeclaredField("restTemplate");
        restTemplateField.setAccessible(true);
        RestTemplate restTemplate = (RestTemplate) restTemplateField.get(ingress);
        SimpleClientHttpRequestFactory requestFactory =
                assertInstanceOf(SimpleClientHttpRequestFactory.class, restTemplate.getRequestFactory());
        Field connectTimeoutField = SimpleClientHttpRequestFactory.class.getDeclaredField("connectTimeout");
        connectTimeoutField.setAccessible(true);
        Field readTimeoutField = SimpleClientHttpRequestFactory.class.getDeclaredField("readTimeout");
        readTimeoutField.setAccessible(true);
        assertEquals(expectedConnectTimeout, connectTimeoutField.get(requestFactory));
        assertEquals(expectedReadTimeout, readTimeoutField.get(requestFactory));
    }

    private static void assertBoundedOutboundTimeouts(RestTemplate restTemplate) throws Exception {
        SimpleClientHttpRequestFactory requestFactory =
                assertInstanceOf(SimpleClientHttpRequestFactory.class, restTemplate.getRequestFactory());
        Field connectTimeoutField = SimpleClientHttpRequestFactory.class.getDeclaredField("connectTimeout");
        connectTimeoutField.setAccessible(true);
        Field readTimeoutField = SimpleClientHttpRequestFactory.class.getDeclaredField("readTimeout");
        readTimeoutField.setAccessible(true);
        assertEquals(BffRuntimeConfiguration.OUTBOUND_CONNECT_TIMEOUT_MILLIS,
                connectTimeoutField.get(requestFactory));
        assertEquals(BffRuntimeConfiguration.OUTBOUND_READ_TIMEOUT_MILLIS,
                readTimeoutField.get(requestFactory));
    }
}
