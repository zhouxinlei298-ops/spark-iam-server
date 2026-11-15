package com.github.sparkzxl.oauth.administration.oauth.infrastructure.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 资源目录登记约束装配
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-28
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ResourceCatalogProperties.class)
public class ResourceCatalogConfiguration {
}
