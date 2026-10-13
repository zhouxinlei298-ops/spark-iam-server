package org.apollo.oauth.administration.protection.infrastructure.config;

import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.protection.sdk.descriptor.config.JsonProtectionDescriptorLoader;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Dynamic保护属性Catalog配置。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Configuration(proxyBeanMethods = false)
public class DynamicProtectedAttributeCatalogConfiguration {

    @Bean
    DynamicProtectedAttributeCatalog dynamicProtectedAttributeCatalog(JsonProtectionDescriptorLoader staticLoader) {
        return DynamicProtectedAttributeCatalog.fromResource(staticLoader);
    }
}
