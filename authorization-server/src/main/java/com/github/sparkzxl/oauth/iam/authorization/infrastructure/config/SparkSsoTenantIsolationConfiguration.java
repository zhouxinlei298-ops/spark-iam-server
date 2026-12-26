package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;
import com.github.sparkzxl.iam.spring.web.sso.SsoSessionCookieService;
import com.github.sparkzxl.iam.sso.SsoSessionService;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.SparkProtocolPolicyService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SparkSsoTenantIsolationFilter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ApolloSSO租户Isolation配置。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Configuration
@IamFeatureEnabled(value = "sso")
public class SparkSsoTenantIsolationConfiguration {

    /**
     * sparkoSSO租户Isolation过滤器。
     *
     * @param cookieServiceProvider         cookie服务提供方参数
     * @param sessionServiceProvider        会话服务提供方参数
     * @param observabilityListenerProvider observability监听器提供方参数
     * @param auditEventPublisherProvider   审计事件Publisher提供方参数
     * @param referenceHasherProvider       referenceHasher提供方参数
     * @param protocolPolicyService         协议策略服务参数
     * @param webSettings                   Web设置参数
     * @return 处理结果
     */
    @Bean
    public SparkSsoTenantIsolationFilter sparkoSsoTenantIsolationFilter(ObjectProvider<SsoSessionCookieService> cookieServiceProvider,
                                                                         ObjectProvider<SsoSessionService> sessionServiceProvider,
                                                                         ObjectProvider<IamObservabilityEventListener> observabilityListenerProvider,
                                                                         ObjectProvider<IamAuditEventPublisher> auditEventPublisherProvider,
                                                                         ObjectProvider<SecurityAuditReferenceHasher> referenceHasherProvider,
                                                                         SparkProtocolPolicyService protocolPolicyService,
                                                                         AuthorizationServerWebSettings webSettings) {
        IamAuditEventPublisher auditEventPublisher = auditEventPublisherProvider.getIfAvailable();
        if (auditEventPublisher == null) {
            return new SparkSsoTenantIsolationFilter(cookieServiceProvider,
                    sessionServiceProvider, observabilityListenerProvider, protocolPolicyService,
                    webSettings.endpoints().authorize());
        }
        return new SparkSsoTenantIsolationFilter(cookieServiceProvider,
                sessionServiceProvider, observabilityListenerProvider, protocolPolicyService,
                webSettings.endpoints().authorize(), referenceHasherProvider.getIfAvailable(), auditEventPublisher);
    }

    /**
     * sparkoSSO租户Isolation过滤器注册。
     *
     * @param filter 过滤器参数
     * @return 处理结果
     */
    @Bean
    public FilterRegistrationBean<SparkSsoTenantIsolationFilter> sparkoSsoTenantIsolationFilterRegistration(
            SparkSsoTenantIsolationFilter filter) {
        FilterRegistrationBean<SparkSsoTenantIsolationFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(filter);
        registration.setName("sparkoSsoTenantIsolationFilter");
        registration.setOrder(filter.order());
        registration.addUrlPatterns(filter.getAuthorizePath());
        return registration;
    }

}
