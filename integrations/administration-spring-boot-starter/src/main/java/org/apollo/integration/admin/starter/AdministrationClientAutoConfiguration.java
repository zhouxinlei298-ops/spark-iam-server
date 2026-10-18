package org.apollo.integration.admin.starter;

import org.apollo.integration.admin.api.principal.onboarding.EnterpriseOnboardingAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAuthAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseCaAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseQualificationAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseSubjectAdministrationOperations;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apollo.integration.admin.http.*;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.integration.admin.api.principal.access.MenuAdministrationOperations;
import org.apollo.integration.admin.api.principal.access.RoleAdministrationOperations;
import org.apollo.integration.admin.api.principal.access.RoleAuthorityAdministrationOperations;

import org.apollo.integration.admin.api.principal.user.UserAdministrationOperations;
import org.apollo.integration.admin.api.principal.access.UserRoleAdministrationOperations;
import org.apollo.integration.admin.api.principal.organization.OrganizationAdministrationOperations;
import org.apollo.integration.admin.api.principal.organization.OrganizationGroupAdministrationOperations;
import org.apollo.integration.admin.api.principal.organization.StationAdministrationOperations;
import org.apollo.integration.admin.api.platform.area.AreaAdministrationOperations;
import org.apollo.integration.admin.api.platform.dictionary.DictionaryAdministrationOperations;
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
                    "spark.iam-server.administration.transport must be 'dubbo' or 'http'; "
                            + "received [%s]. The protocol is fixed by deployment configuration "
                            + "and cannot be missing or ambiguous.", properties.getTransport()));
        }
        switch (resolved) {
            case DUBBO:
                if (!hasClass("org.apache.dubbo.config.annotation.DubboReference")) {
                    throw new IllegalStateException(
                            "spark.iam-server.administration.transport=dubbo requires the Dubbo runtime "
                                    + "(org.apache.dubbo:dubbo) on the classpath, but DubboReference is absent.");
                }
                break;
            case HTTP:
                if (properties.getHttpBaseUrl() == null || properties.getHttpBaseUrl().trim().isEmpty()) {
                    throw new IllegalStateException(
                            "spark.iam-server.administration.transport=http requires "
                                    + "spark.iam-server.administration.http-base-url to be set.");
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
    @ConditionalOnProperty(prefix = "spark.iam-server.administration", name = "transport", havingValue = "http")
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
        AreaAdministrationOperations areaAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpAreaAdministrationOperations(executor);
        }

        @Bean
        @ConditionalOnMissingBean
        DictionaryAdministrationOperations dictionaryAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpDictionaryAdministrationOperations(executor);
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
        EnterpriseOnboardingAdministrationOperations enterpriseOnboardingAdministrationOperations(HttpInvocationExecutor executor) {
            return new HttpEnterpriseOnboardingAdministrationOperations(executor);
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
