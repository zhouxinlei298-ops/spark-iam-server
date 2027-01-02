package com.github.sparkzxl.oauth.bff.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebContracts;
import com.github.sparkzxl.iam.bff.BffCookiePolicy;
import com.github.sparkzxl.iam.bff.BffCsrfTokenService;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationUrlBuilder;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidenceStore;
import com.github.sparkzxl.iam.oauth2.client.extension.OAuth2ConverterFactory;
import com.github.sparkzxl.iam.oauth2.client.par.OAuth2ParClient;
import com.github.sparkzxl.iam.oauth2.client.support.OAuth2ClientInfrastructureFactory;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistrationRepository;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2TokenClient;
import com.github.sparkzxl.iam.oidc.client.OidcAuthorizationRequestService;
import com.github.sparkzxl.iam.oidc.client.OidcLoginRoute;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import com.google.common.collect.Lists;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import com.github.sparkzxl.oauth.bff.application.service.*;
import com.github.sparkzxl.iam.bff.BffLogoutTransactionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.api.BffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.api.RestTemplateBffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.BffSecurityAuditProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.BffTenantSwitchSecurityAuditEventFactory;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.BffTenantSwitchSecurityAuditIngress;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.RestTemplateBffTenantSwitchSecurityAuditIngress;
import com.github.sparkzxl.oauth.bff.infrastructure.sensitiveoperation.BffSensitiveOperationInvalidationProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.sensitiveoperation.RestTemplateSensitiveOperationInvalidationClient;
import com.github.sparkzxl.oauth.bff.infrastructure.sensitiveoperation.SensitiveOperationInvalidationClient;
import com.github.sparkzxl.oauth.bff.infrastructure.context.BffCorrelationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.*;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import com.github.sparkzxl.oauth.sharedkernel.storage.StorageMode;
import com.github.sparkzxl.security.keyring.api.BffTenantContextSigner;
import com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import java.util.List;

/**
 * BFFRuntime配置。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@Import(SecurityKeyringConfiguration.class)
@Configuration
@EnableConfigurationProperties({BffProperties.class, BffSecurityAuditProperties.class,
        BffSensitiveOperationInvalidationProperties.class})
@ConditionalOnProperty(prefix = "spark-iam.bff", name = "enabled", havingValue = "true")
public class BffRuntimeConfiguration {

    /**
     * BFF 同进程出站调用（管理面 API、令牌撤销）的固定连接超时（毫秒）。
     *
     * <p>刻意不提供配置项：这些出站调用面向部署内的管理面与授权服务器，超时属于"进程不被拖死"的
     * 硬约束而非环境差异，多一个配置项只会多一处可漂移的事实。需要调整时改代码并走发布。</p>
     */
    static final int OUTBOUND_CONNECT_TIMEOUT_MILLIS = 3_000;

    /**
     * BFF 同进程出站调用的固定读取超时（毫秒）。取值大于令牌撤销与管理面代理的常见耗时，
     * 同时保证授权服务器异常时请求线程不会被无限占用。
     */
    static final int OUTBOUND_READ_TIMEOUT_MILLIS = 5_000;

    /**
     * 服务端接片流式转发的读取超时：覆盖单片转发与供应商上传链路。
     */
    static final int OUTBOUND_STREAMING_READ_TIMEOUT_MILLIS = 120_000;

    /**
     * 接片流式连接池总连接上限。
     */
    static final int OUTBOUND_STREAMING_MAX_TOTAL = 200;

    /**
     * 接片流式连接池单路由（同一管理面地址）连接上限。
     */
    static final int OUTBOUND_STREAMING_MAX_PER_ROUTE = 100;

    /**
     * BFFOIDC回调服务。
     *
     * @param oidcLoginRoute OIDC登录路由参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(BffOidcCallbackService.class)
    public BffOidcCallbackService bffOidcCallbackService(OidcLoginRoute oidcLoginRoute) {
        return oidcLoginRoute::authenticate;
    }

    /**
     * 校验恢复记录 TTL 与 BFF state TTL 的关系（恢复 TTL 不得大于 state TTL）。
     *
     * <p>关系不成立时启动期直接失败：恢复记录比客户端事务活得久会引导浏览器进入无法验证的回调。</p>
     *
     * @param properties  BFF 配置属性（state TTL 来源）
     * @param environment 运行环境（框架恢复 TTL 属性来源）
     * @return 校验器；构造即校验
     */
    @Bean
    public BffRecoveryTtlContractValidator bffRecoveryTtlContractValidator(BffProperties properties,
                                                                           Environment environment) {
        Duration interactionRecoveryTtl = environment.getProperty(
                AuthorizationServerWebContracts.INTERACTION_RECOVERY_TTL_PROPERTY, Duration.class);
        Duration interactionTtl = environment.getProperty(
                AuthorizationServerWebContracts.INTERACTION_TTL_PROPERTY, Duration.class);
        return new BffRecoveryTtlContractValidator(properties.getStateTtl(),
                interactionRecoveryTtl,
                interactionTtl);
    }

    /**
     * 校验 BFF 存储模式：进程内存储必须显式豁免，避免多实例部署静默退化。
     *
     * @param properties  BFF 配置属性（存储模式来源）
     * @param environment 运行环境（豁免开关来源）
     * @return 校验器；构造即校验
     */
    @Bean
    public BffStorageModeContractValidator bffStorageModeContractValidator(BffProperties properties,
                                                                          Environment environment) {
        boolean allowInMemory = Boolean.TRUE.equals(environment.getProperty(
                BffStorageModeContractValidator.ALLOW_MEMORY_MODE_PROPERTY, Boolean.class));
        return new BffStorageModeContractValidator(properties.getStorageMode(), allowInMemory);
    }

    /**
     * BFF令牌Revocation。
     *
     * @param properties             properties参数
     * @param registrationRepository 注册Repository参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(BffTokenRevocation.class)
    public BffTokenRevocation bffTokenRevocation(BffProperties properties,
                                                 OidcClientRegistrationRepository registrationRepository) {
        return new RestTemplateBffTokenRevocation(boundedOutboundRestTemplate(), registrationRepository,
                properties.getRegistrationId());
    }

    /**
     * PAR（RFC 9126）客户端。
     *
     * <p>复用与令牌撤销相同的受限出站 RestTemplate（连接/读取超时受控）；客户端认证方式由注册配置
     * 决定，本项目第一版固定 {@code client_secret_post}。</p>
     *
     * <p>依赖性质说明：本 bean 暴露的是框架 A 类端口 {@link OAuth2ParClient}，经框架工厂入口
     * {@link OAuth2ClientInfrastructureFactory} 创建，不再直接实例化 B 类实现。宿主使用自有受限出站
     * RestTemplate，与框架默认装配的传输入口不同，因此仍由宿主显式注册；优先使用容器内
     * {@link OAuth2ConverterFactory}（当 {@code spark-iam.oauth2} 自动配置开启时提供），未启用
     * {@code spark-iam.oauth2} 自动配置时回退 {@link OAuth2ConverterFactory#standard()}，保持 BFF 独立可启动。</p>
     *
     * @param converterFactoryProvider OAuth2 客户端 Converter 聚合提供者
     * @return PAR 客户端
     */
    @Bean
    @ConditionalOnMissingBean(OAuth2ParClient.class)
    public OAuth2ParClient bffParClient(ObjectProvider<OAuth2ConverterFactory> converterFactoryProvider) {
        OAuth2ConverterFactory converterFactory = converterFactoryProvider.getIfAvailable(OAuth2ConverterFactory::standard);
        return OAuth2ClientInfrastructureFactory.restTemplateParClient(boundedOutboundRestTemplate(), converterFactory);
    }

    /**
     * BFF会话存储。
     *
     * @param properties                     properties参数
     * @param redisOpsProvider               redisOps提供方参数
     * @param objectMapperProvider           objectMapper提供方参数
     * @param registrationRepositoryProvider 注册Repository提供方参数
     * @param observabilityListenerProvider  observability监听器提供方参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(BffSessionStore.class)
    public BffSessionStore bffSessionStore(BffProperties properties, ObjectProvider<RedisOps> redisOpsProvider,
                                           ObjectProvider<ObjectMapper> objectMapperProvider,
                                           ObjectProvider<OAuth2ClientRegistrationRepository> registrationRepositoryProvider,
                                           ObjectProvider<IamObservabilityEventListener> observabilityListenerProvider) {
        StorageMode storageMode = properties.getStorageMode();
        if (storageMode == null) {
            throw new IllegalStateException("BFF storage mode is not configured");
        }
        if (storageMode == StorageMode.MEMORY) {
            return new InMemoryBffSessionStore();
        }
        if (storageMode == StorageMode.REDIS) {
            return new RedisBffSessionStore(requiredDependency(redisOpsProvider, "RedisOps"),
                    requiredDependency(objectMapperProvider, "ObjectMapper"),
                    requiredDependency(registrationRepositoryProvider, "OAuth2ClientRegistrationRepository"),
                    observabilityListenerProvider.getIfAvailable());
        }
        throw new IllegalStateException("Unsupported BFF storage mode: " + storageMode);
    }

    /**
     * BFFCookie策略。
     *
     * @param properties properties参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean
    public BffCookiePolicy bffCookiePolicy(BffProperties properties) {
        return new BffCookiePolicy(properties.getCookieName(), "/", null,
                properties.getSessionTtl(), properties.isCookieSecure(), true, "Lax");
    }

    /**
     * BFF会话Cookie服务。
     *
     * @param properties   properties参数
     * @param cookiePolicy cookie策略参数
     * @param cookieWriter cookieWriter参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean
    public BffSessionCookieService bffSessionCookieService(BffProperties properties,
                                                           BffCookiePolicy cookiePolicy,
                                                           com.github.sparkzxl.iam.spring.web.bff.BffCookieWriter cookieWriter) {
        requirePositiveSessionTtl(properties);
        requireRefreshSettings(properties);
        return new BffSessionCookieService(properties, cookiePolicy, cookieWriter);
    }

    /**
     * sparkIamBFF会话存储。
     *
     * @param sessionStore 会话存储参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(com.github.sparkzxl.iam.bff.BffSessionStore.class)
    public com.github.sparkzxl.iam.bff.BffSessionStore sparkIamBffSessionStore(
            BffSessionStore sessionStore) {
        return new SparkIamBffSessionStoreAdapter(sessionStore);
    }

    /**
     * BFF响应Assembler。
     *
     * @param properties     properties参数
     * @param adminApiClient 管理Api客户端参数
     * @param objectMapper   objectMapper参数
     * @param contract       部署契约参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean
    public BffResponseAssembler bffResponseAssembler(BffProperties properties,
                                                     BffAdminApiClient adminApiClient,
                                                     ObjectMapper objectMapper,
                                                     DeploymentContract contract) {
        return new BffResponseAssembler(properties, adminApiClient, objectMapper, contract);
    }

    /**
     * 管理ApiProxy应用服务。
     *
     * @param adminApiClient 管理Api客户端参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean
    public AdminApiProxyApplicationService adminApiProxyApplicationService(BffAdminApiClient adminApiClient) {
        return new AdminApiProxyApplicationService(adminApiClient);
    }

    /**
     * 租户切换应用服务。
     *
     * @param sessionStore         会话存储参数
     * @param auditIngressProvider 审计入口提供方参数
     * @param invalidationProvider 敏感操作作废客户端提供方参数
     * @param responseAssembler    响应Assembler参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean
    public TenantSwitchApplicationService tenantSwitchApplicationService(
            BffSessionStore sessionStore,
            ObjectProvider<BffTenantSwitchSecurityAuditIngress> auditIngressProvider,
            ObjectProvider<SensitiveOperationInvalidationClient> invalidationProvider,
            BffResponseAssembler responseAssembler) {
        return new TenantSwitchApplicationService(sessionStore, auditIngressProvider,
                invalidationProvider.getIfAvailable(), responseAssembler);
    }

    /**
     * BFF令牌应用服务。
     *
     * @param properties             properties参数
     * @param sessionStore           会话存储参数
     * @param registrationRepository 注册Repository参数
     * @param tokenClientProvider    令牌客户端提供方参数
     * @param csrfTokenService       csrf令牌服务参数
     * @param listenerProvider       监听器提供方参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean
    public BffTokenApplicationService bffTokenApplicationService(BffProperties properties,
                                                                 BffSessionStore sessionStore,
                                                                 OidcClientRegistrationRepository registrationRepository,
                                                                 ObjectProvider<OAuth2TokenClient> tokenClientProvider,
                                                                 BffCsrfTokenService csrfTokenService,
                                                                 ObjectProvider<IamObservabilityEventListener> listenerProvider) {
        return new BffTokenApplicationService(properties, sessionStore, registrationRepository,
                tokenClientProvider.getIfAvailable(), csrfTokenService, listenerProvider.getIfAvailable());
    }

    /**
     * BFF认证应用服务。
     *
     * @param properties                              properties参数
     * @param sessionStore                            会话存储参数
     * @param cookieService                           cookie服务参数
     * @param registrationRepository                  注册Repository参数
     * @param oidcAuthorizationRequestServiceProvider OIDC授权请求服务提供方参数
     * @param authorizationUrlBuilderProvider         授权URL构建器提供方参数
     * @param callbackService                         回调服务参数
     * @param evidenceStore                           evidence存储参数
     * @param tokenRevocation                         令牌Revocation参数
     * @param csrfTokenService                        csrf令牌服务参数
     * @param listenerProvider                        监听器提供方参数
     * @param responseAssembler                       响应Assembler参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean
    public BffAuthenticationApplicationService bffAuthenticationApplicationService(
            BffProperties properties,
            BffSessionStore sessionStore,
            BffSessionCookieService cookieService,
            OidcClientRegistrationRepository registrationRepository,
            ObjectProvider<OidcAuthorizationRequestService> oidcAuthorizationRequestServiceProvider,
            ObjectProvider<OAuth2AuthorizationUrlBuilder> authorizationUrlBuilderProvider,
            ObjectProvider<OAuth2ParClient> parClientProvider,
            BffOidcCallbackService callbackService,
            ExternalLoginEvidenceStore evidenceStore,
            BffTokenRevocation tokenRevocation,
            BffCsrfTokenService csrfTokenService,
            ObjectProvider<IamObservabilityEventListener> listenerProvider,
            BffResponseAssembler responseAssembler) {
        return new BffAuthenticationApplicationService(properties, sessionStore, cookieService,
                registrationRepository, oidcAuthorizationRequestServiceProvider.getIfAvailable(),
                authorizationUrlBuilderProvider.getIfAvailable(), parClientProvider.getIfAvailable(),
                callbackService, evidenceStore,
                tokenRevocation, csrfTokenService, listenerProvider.getIfAvailable(), responseAssembler);
    }

    /**
     * BFF会话令牌Revocation支持。
     *
     * @param tokenRevocation        令牌Revocation参数
     * @param registrationRepository 注册Repository参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean
    public BffSessionTokenRevocationSupport bffSessionTokenRevocationSupport(BffTokenRevocation tokenRevocation,
            OidcClientRegistrationRepository registrationRepository) {
        return new BffSessionTokenRevocationSupport(tokenRevocation, registrationRepository);
    }

    /**
     * BFF会话应用服务。
     *
     * @param sessionStore                   会话存储参数
     * @param cookieService                  cookie服务参数
     * @param tokenRevocationSupport         令牌Revocation支持参数
     * @param listenerProvider               监听器提供方参数
     * @param responseAssembler              响应Assembler参数
     * @param tenantSwitchApplicationService 租户切换应用服务参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean
    public BffSessionApplicationService bffSessionApplicationService(
            BffSessionStore sessionStore,
            BffSessionCookieService cookieService,
            BffSessionTokenRevocationSupport tokenRevocationSupport,
            ObjectProvider<IamObservabilityEventListener> listenerProvider,
            BffResponseAssembler responseAssembler,
            TenantSwitchApplicationService tenantSwitchApplicationService,
            ObjectProvider<SensitiveOperationInvalidationClient> invalidationProvider) {
        return new BffSessionApplicationService(sessionStore, cookieService, tokenRevocationSupport,
                listenerProvider.getIfAvailable(), responseAssembler,
                tenantSwitchApplicationService, invalidationProvider.getIfAvailable());
    }

    /**
     * 敏感操作上下文作废客户端（默认关闭；启用时校验部署本地端点与服务凭据）。
     *
     * @param properties 作废入口配置
     * @return 作废客户端
     */
    @Bean
    @ConditionalOnProperty(prefix = "spark-iam.bff.sensitive-operation-invalidation",
            name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean(SensitiveOperationInvalidationClient.class)
    public SensitiveOperationInvalidationClient sensitiveOperationInvalidationClient(
            BffSensitiveOperationInvalidationProperties properties,
            // 与授权服务器同键读取：BFF 不依赖 AS 内部类型（模块隔离），也不再复制一份 token 配置。
            @org.springframework.beans.factory.annotation.Value(
                    "${spark-iam.sensitive-operation.context-invalidation.service-token:}") String sharedServiceToken) {
        URI invalidationUri = properties.getInvalidationUri();
        if (!isSecureAuditIngressUri(invalidationUri)) {
            throw new IllegalStateException(
                    "BFF sensitive operation invalidation URI must use HTTPS or local loopback HTTP");
        }
        // 凭据与授权服务器同键（同一 Spring 环境）：删除 BFF 侧重复配置项。
        String serviceToken = sharedServiceToken;
        if (StringUtils.isBlank(serviceToken)) {
            throw new IllegalStateException("BFF sensitive operation invalidation service token is not configured "
                    + "(spark-iam.sensitive-operation.context-invalidation.service-token)");
        }
        return new RestTemplateSensitiveOperationInvalidationClient(invalidationUri,
                serviceToken, properties.getConnectTimeout(), properties.getReadTimeout());
    }

    /**
     * BFF会话安全应用服务。
     *
     * @param sessionStore           会话存储参数
     * @param cookieService          cookie服务参数
     * @param tokenRevocationSupport 令牌Revocation支持参数
     * @param csrfTokenService       csrf令牌服务参数
     * @param listenerProvider       监听器提供方参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean
    public BffSessionSecurityApplicationService bffSessionSecurityApplicationService(
            BffSessionStore sessionStore,
            BffSessionCookieService cookieService,
            BffSessionTokenRevocationSupport tokenRevocationSupport,
            BffCsrfTokenService csrfTokenService,
            ObjectProvider<IamObservabilityEventListener> listenerProvider) {
        return new BffSessionSecurityApplicationService(sessionStore, cookieService, tokenRevocationSupport,
                csrfTokenService, listenerProvider.getIfAvailable());
    }

    /**
     * 装配唯一的管理面出站 HTTP 出口。
     *
     * <p>该出口刻意不提供 Host 覆盖点：即使 BFF 与 Administration 同进程部署，管理面访问也只能走
     * 配置的绝对 HTTP(S) 地址，避免以同进程注入的适配器替代网络调用。</p>
     *
     * @param contract     部署契约，提供进程内管理面出站基址
     * @param objectMapper 用于下游 JSON 响应的序列化器
     * @param signer       同批发布的 purpose tenant-context signer
     * @return 管理面出站 HTTP 客户端
     */
    @Bean
    public BffAdminApiClient bffAdminApiClient(DeploymentContract contract, ObjectMapper objectMapper,
                                               BffTenantContextSigner signer,
                                               RestTemplate streamingBffRestTemplate) {
        RestTemplate restTemplate = configuredRestTemplate(objectMapper);
        return new RestTemplateBffAdminApiClient(restTemplate,
                streamingBffRestTemplate,
                contract.internalBaseUri(),
                signer,
                objectMapper);
    }

    private RestTemplate configuredRestTemplate(ObjectMapper objectMapper) {
        RestTemplate restTemplate = boundedOutboundRestTemplate();
        List<HttpMessageConverter<?>> converters = restTemplate.getMessageConverters();
        converters.removeIf(converter -> converter instanceof StringHttpMessageConverter
                || converter instanceof MappingJackson2HttpMessageConverter);
        converters.add(new StringHttpMessageConverter(StandardCharsets.UTF_8));
        converters.add(new MappingJackson2HttpMessageConverter(objectMapper));
        return restTemplate;
    }

    /**
     * 创建带固定超时的同进程出站 RestTemplate。
     *
     * <p>默认 {@code RestTemplate} 使用 JDK HttpURLConnection 且连接/读取超时均为无限：授权服务器或管理面
     * 异常时会把调用线程一直占住（撤销令牌发生在退出与会话撤销的同步路径上），因此这里统一写死超时。</p>
     *
     * @return 带连接与读取超时的 RestTemplate
     */
    private static RestTemplate boundedOutboundRestTemplate() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(OUTBOUND_CONNECT_TIMEOUT_MILLIS);
        requestFactory.setReadTimeout(OUTBOUND_READ_TIMEOUT_MILLIS);
        return new RestTemplate(requestFactory);
    }

    /**
     * 接片流式出站连接池：池化 Apache HttpClient，接片/下载同源路径复用长连接。
     *
     * <p>由容器管理生命周期（destroyMethod=close），进程关闭时一并停止空闲连接
     * 驱逐线程并释放连接；连接获取超时与建连超时一致，避免前端 PUT 在连接耗尽时无限等待。</p>
     *
     * @return 可关闭的流式出站客户端
     */
    @Bean(destroyMethod = "close")
    public CloseableHttpClient streamingBffHttpClient() {
        PoolingHttpClientConnectionManager connectionManager = new PoolingHttpClientConnectionManager();
        connectionManager.setMaxTotal(OUTBOUND_STREAMING_MAX_TOTAL);
        connectionManager.setDefaultMaxPerRoute(OUTBOUND_STREAMING_MAX_PER_ROUTE);
        RequestConfig requestConfig =
                RequestConfig.custom()
                        .setConnectTimeout(OUTBOUND_CONNECT_TIMEOUT_MILLIS)
                        .setSocketTimeout(OUTBOUND_STREAMING_READ_TIMEOUT_MILLIS)
                        .setConnectionRequestTimeout(OUTBOUND_CONNECT_TIMEOUT_MILLIS)
                        .build();
        return HttpClients.custom()
                .setConnectionManager(connectionManager)
                .setDefaultRequestConfig(requestConfig)
                .evictExpiredConnections()
                .evictIdleConnections(30, TimeUnit.SECONDS)
                .build();
    }

    /**
     * 创建服务端接片流式出站 RestTemplate。
     *
     * <p>关闭请求体缓冲（{@code bufferRequestBody=false}），分片字节按流直传下游，
     * 内存占用不随分片大小增长；读取超时放宽到分片转发与供应商上传链路的实际耗时，
     * 避免慢客户端单片转发被通用出站超时截断。</p>
     *
     * @param streamingBffHttpClient 容器管理的流式出站客户端
     * @return 流式 RestTemplate
     */
    @Bean
    public RestTemplate streamingBffRestTemplate(CloseableHttpClient streamingBffHttpClient) {
        return new RestTemplate(new HttpComponentsClientHttpRequestFactory(streamingBffHttpClient));
    }

    /**
     * 装配 BFF 租户切换的部署本地可靠安全审计入口。
     *
     * @param properties 审计入口配置
     * @return BFF 租户切换安全审计入口
     */
    @Bean
    @ConditionalOnProperty(prefix = "spark-iam.bff.security-audit", name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean(BffTenantSwitchSecurityAuditIngress.class)
    public BffTenantSwitchSecurityAuditIngress bffTenantSwitchSecurityAuditIngress(
            BffSecurityAuditProperties properties) {
        URI ingressUri = properties.getIngressUri();
        if (!isSecureAuditIngressUri(ingressUri)) {
            throw new IllegalStateException("BFF security audit ingress URI must use HTTPS or local loopback HTTP");
        }
        if (StringUtils.isBlank(properties.getServiceToken())) {
            throw new IllegalStateException("BFF security audit service token is not configured");
        }
        if (StringUtils.isBlank(properties.getIdempotencyKeySecret())) {
            throw new IllegalStateException("BFF security audit idempotency key secret is not configured");
        }
        return new RestTemplateBffTenantSwitchSecurityAuditIngress(securityAuditRestTemplate(properties), ingressUri,
                properties.getServiceToken(), new BffTenantSwitchSecurityAuditEventFactory(
                properties.getIdempotencyKeySecret()));
    }

    private RestTemplate securityAuditRestTemplate(BffSecurityAuditProperties properties) {
        int connectTimeout = boundedTimeoutMillis(properties.getConnectTimeout(), "connect");
        int readTimeout = boundedTimeoutMillis(properties.getReadTimeout(), "read");
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(readTimeout);
        return new RestTemplate(requestFactory);
    }

    private int boundedTimeoutMillis(Duration timeout, String name) {
        long milliseconds;
        try {
            milliseconds = timeout == null ? 0L : timeout.toMillis();
        } catch (ArithmeticException ex) {
            throw new IllegalStateException("BFF security audit " + name + " timeout is out of range", ex);
        }
        if (milliseconds <= 0L || milliseconds > Integer.MAX_VALUE) {
            throw new IllegalStateException("BFF security audit " + name + " timeout is out of range");
        }
        return (int) milliseconds;
    }

    /**
     * BFFCorrelation过滤器。
     *
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "bffCorrelationFilter")
    public FilterRegistrationBean<BffCorrelationFilter> bffCorrelationFilter() {
        FilterRegistrationBean<BffCorrelationFilter> registration = new FilterRegistrationBean<>(new BffCorrelationFilter());
        registration.setUrlPatterns(Collections.singletonList("/bff/*"));
        registration.setName("bffCorrelationFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    /**
     * sparkoWebBFF认证过滤器。
     *
     * @param sessionStore                  会话存储参数
     * @param cookieService                 cookie服务参数
     * @param observabilityListenerProvider observability监听器提供方参数
     * @param tokenApplicationService       令牌应用服务参数
     * @param csrfTokenService              csrf令牌服务参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "sparkoWebBffAuthenticationFilter")
    public FilterRegistrationBean<SparkWebBffAuthenticationFilter> sparkoWebBffAuthenticationFilter(
            BffSessionStore sessionStore, BffSessionCookieService cookieService,
            ObjectProvider<IamObservabilityEventListener> observabilityListenerProvider,
            BffTokenApplicationService tokenApplicationService,
            BffCsrfTokenService csrfTokenService) {
        FilterRegistrationBean<SparkWebBffAuthenticationFilter> registration = new FilterRegistrationBean<>(
                new SparkWebBffAuthenticationFilter(sessionStore, cookieService,
                        observabilityListenerProvider.getIfAvailable(), tokenApplicationService, csrfTokenService));
        List<String> urlPatterns = Lists.newArrayList("/bff/session",
                "/bff/context-tenant",
                "/bff/logout-oidc",
                "/bff/change-tenant",
                "/bff/admin/*",
                "/bff/me/*",
                "/bff/security/*");
        registration.setUrlPatterns(urlPatterns);
        registration.setName("sparkoWebBffAuthenticationFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        return registration;
    }

    /**
     * WebBFF安全过滤器Chain。
     *
     * @param http HTTP参数
     * @return 处理结果
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE + 1)
    @ConditionalOnClass(SecurityFilterChain.class)
    public SecurityFilterChain webBffSecurityFilterChain(HttpSecurity http) throws Exception {
        http.requestMatcher(new AntPathRequestMatcher("/bff/**"))
                .csrf().disable()
                .requestCache().disable()
                .securityContext().disable()
                .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                .and()
                .authorizeRequests().anyRequest().permitAll()
                .and()
                .httpBasic().disable()
                .formLogin().disable()
                .logout().disable();
        return http.build();
    }

    /**
     * 装配独立于登录会话的退出状态存储。
     *
     * @param properties    BFF 存储模式配置
     * @param redisProvider 显式 Redis 模式所需的访问器
     * @return 浏览器绑定的一次性退出状态存储
     */
    @Bean
    public BffLogoutTransactionStore bffLogoutTransactionStore(
            BffProperties properties, ObjectProvider<RedisOps> redisProvider) {
        if (properties.getStorageMode() == StorageMode.MEMORY) {
            return new InMemoryBffLogoutTransactionStore();
        }
        return new RedisBffLogoutTransactionStore(requiredDependency(redisProvider, "RedisOps"));
    }

    /**
     * 装配管理端 OIDC 退出协调服务。
     *
     * @param properties     Cookie 配置
     * @param transactions   独立退出状态存储
     * @param sessionService 统一的本地退出服务
     * @param registrations  受管 OIDC 客户端注册仓库
     * @param contract       部署契约
     * @return OIDC 退出发起与回调服务
     */
    @Bean
    public BffLogoutApplicationService bffLogoutApplicationService(BffProperties properties,
                                                                   DeploymentContract contract,
                                                                   BffLogoutTransactionStore transactions,
                                                                   BffSessionApplicationService sessionService, OidcClientRegistrationRepository registrations) {
        return new BffLogoutApplicationService(properties, transactions, sessionService, registrations, contract);
    }

    private void requirePositiveSessionTtl(BffProperties properties) {
        Duration sessionTtl = properties.getSessionTtl();
        if (sessionTtl == null || sessionTtl.isZero() || sessionTtl.isNegative()) {
            throw new IllegalStateException("BFF session TTL must be positive");
        }
    }

    private boolean isSecureAuditIngressUri(URI ingressUri) {
        if (ingressUri == null || !ingressUri.isAbsolute() || StringUtils.isBlank(ingressUri.getHost())) {
            return false;
        }
        if ("https".equalsIgnoreCase(ingressUri.getScheme())) {
            return true;
        }
        String host = ingressUri.getHost();
        return "http".equalsIgnoreCase(ingressUri.getScheme())
                && ("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host)
                || "::1".equals(host) || "[::1]".equals(host));
    }

    private void requireRefreshSettings(BffProperties properties) {
        Duration refreshSkew = properties.getTokenRefreshSkew();
        if (refreshSkew == null || refreshSkew.isNegative()) {
            throw new IllegalStateException("BFF token refresh skew must not be negative");
        }
        Duration refreshLockTtl = properties.getRefreshLockTtl();
        if (refreshLockTtl == null || refreshLockTtl.isZero() || refreshLockTtl.isNegative()) {
            throw new IllegalStateException("BFF refresh lock TTL must be positive");
        }
    }

    private <T> T requiredDependency(ObjectProvider<T> provider, String name) {
        T dependency = provider.getIfAvailable();
        if (dependency == null) {
            throw new IllegalStateException("BFF " + name + " is required for Redis storage");
        }
        return dependency;
    }
}
