package org.apollo.integration.admin.starter;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apollo.integration.admin.http.*;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.access.MenuAdministrationOperations;
import org.apollo.oauth.administration.api.access.RoleAdministrationOperations;
import org.apollo.oauth.administration.api.access.RoleAuthorityAdministrationOperations;
import org.apollo.oauth.administration.api.authentication.TokenAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.*;
import org.apollo.oauth.administration.api.identity.UserAdministrationOperations;
import org.apollo.oauth.administration.api.identity.UserRoleAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationGroupAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationScopeAdministrationOperations;
import org.apollo.oauth.administration.api.organization.StationAdministrationOperations;
import org.apollo.oauth.administration.api.platform.PlatformAdministrationOperations;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationOperations;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAdministrationOperations;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.client.RestOperations;
import org.springframework.web.client.RestTemplate;

/**
 * 管理客户端Auto配置。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Configuration
@EnableConfigurationProperties(AdministrationTransportProperties.class)
public class AdministrationClientAutoConfiguration {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private AdministrationTransportProperties properties;

    /**
     * 管理Transport选择。
     *
     * @return 处理结果
     */
    @Bean
    TransportSelection administrationTransportSelection() {
        AdministrationTransportProperties.Transport resolved =
                AdministrationTransportProperties.Transport.parse(properties.getTransport());
        if (resolved == null) {
            throw new IllegalStateException(String.format(
                    "apollo.user-center.administration.transport must be 'dubbo' or 'http'; "
                            + "received [%s]. The protocol is fixed by deployment configuration "
                            + "and cannot be missing or ambiguous.", properties.getTransport()));
        }
        switch (resolved) {
            case DUBBO:
                if (!hasClass("org.apache.dubbo.config.annotation.DubboReference")) {
                    throw new IllegalStateException(
                            "apollo.user-center.administration.transport=dubbo requires the Dubbo runtime "
                                    + "(org.apache.dubbo:dubbo) on the classpath, but DubboReference is absent.");
                }
                break;
            case HTTP:
                if (properties.getHttpBaseUrl() == null || properties.getHttpBaseUrl().trim().isEmpty()) {
                    throw new IllegalStateException(
                            "apollo.user-center.administration.transport=http requires "
                                    + "apollo.user-center.administration.http-base-url to be set.");
                }
                break;
            default:
                throw new IllegalStateException("Unsupported transport: " + resolved);
        }
        return new TransportSelection(resolved);
    }

    /**
     * HTTPTransport配置。
     *
     * @author zhouxinlei
     * @since 2026-07-21
     */
    @Configuration
    @ConditionalOnProperty(prefix = "apollo.user-center.administration", name = "transport", havingValue = "http")
    static class HttpTransportConfiguration {

        @Autowired
        private AdministrationTransportProperties properties;

        /**
         * 管理RestOperations。
         *
         * @param objectMapperProvider objectMapper提供方参数
         * @return 处理结果
         */
        @Bean
        @ConditionalOnMissingBean(RestOperations.class)
        RestOperations administrationRestOperations(ObjectProvider<ObjectMapper> objectMapperProvider) {
            ObjectMapper objectMapper = objectMapperProvider.getIfAvailable();
            if (objectMapper == null) {
                objectMapper = new ObjectMapper();
            }
            RestTemplate restTemplate = new RestTemplate(buildFactory(properties));
            List<HttpMessageConverter<?>> converters = restTemplate.getMessageConverters();
            converters.removeIf(converter -> converter instanceof StringHttpMessageConverter
                    || converter instanceof MappingJackson2HttpMessageConverter);
            converters.add(new StringHttpMessageConverter(StandardCharsets.UTF_8));
            converters.add(new MappingJackson2HttpMessageConverter(objectMapper));
            return restTemplate;
        }

        @Bean
        @ConditionalOnMissingBean
        HttpInvocationExecutor administrationHttpInvocationExecutor(RestOperations restOperations,
                                                                    ObjectProvider<ObjectMapper> objectMapperProvider) {
            ObjectMapper mapper = objectMapperProvider.getIfAvailable();
            if (mapper == null) {
                mapper = new ObjectMapper();
            }
            return new HttpInvocationExecutor(restOperations, mapper, properties.getHttpBaseUrl());
        }

        @Bean
        @ConditionalOnMissingBean
        PlatformAdministrationOperations platformAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpPlatformAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        UserAdministrationOperations userAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpUserAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        UserRoleAdministrationOperations userRoleAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpUserRoleAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        OrganizationAdministrationOperations organizationAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpOrganizationAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        OrganizationGroupAdministrationOperations organizationGroupAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpOrganizationGroupAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        OrganizationScopeAdministrationOperations organizationScopeAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpOrganizationScopeAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        StationAdministrationOperations stationAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpStationAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        EnterpriseAdministrationOperations enterpriseAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpEnterpriseAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        EnterpriseAuthAdministrationOperations enterpriseAuthAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpEnterpriseAuthAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        EnterpriseCaAdministrationOperations enterpriseCaAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpEnterpriseCaAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        EnterpriseQualificationAdministrationOperations enterpriseQualificationAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpEnterpriseQualificationAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        EnterpriseSubjectAdministrationOperations enterpriseSubjectAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpEnterpriseSubjectAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        RoleAdministrationOperations roleAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpRoleAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        RoleAuthorityAdministrationOperations roleAuthorityAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpRoleAuthorityAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        MenuAdministrationOperations menuAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpMenuAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        ThirdLoginUserAdministrationOperations thirdLoginUserAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpThirdLoginUserAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        TokenAdministrationOperations tokenAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpTokenAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        ThirdLoginApplicationOperations thirdLoginApplicationOperations(HttpInvocationExecutor executor) {
            return new HttpThirdLoginApplicationOperations(executor);
        }

        private static ClientHttpRequestFactory buildFactory(AdministrationTransportProperties properties) {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(properties.getHttpConnectTimeoutMs());
            factory.setReadTimeout(properties.getHttpReadTimeoutMs());
            return factory;
        }
    }

    private boolean hasClass(String name) {
        try {
            Class.forName(name, false, applicationContext.getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Transport选择。
     *
     * @author zhouxinlei
     * @since 2026-07-21
     */
    public static final class TransportSelection {
        private final AdministrationTransportProperties.Transport transport;

        TransportSelection(AdministrationTransportProperties.Transport transport) {
            this.transport = transport;
        }

        /**
         * 获取Transport。
         *
         * @return 处理结果
         */
        public AdministrationTransportProperties.Transport getTransport() {
            return transport;
        }
    }
}
