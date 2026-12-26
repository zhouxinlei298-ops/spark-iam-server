package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerSecurityEndpointContributor;
import com.github.sparkzxl.web.interceptor.DefaultInnerInterceptorFactory;
import com.github.sparkzxl.web.interceptor.InnerInterceptorFactory;
import com.github.sparkzxl.web.properties.WebProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * SparkIamWeb配置。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Configuration
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class SparkIamWebConfiguration {

    /**
     * sparkIamInner拦截器工厂。
     *
     * @return 处理结果
     */
    @Bean
    @Primary
    public InnerInterceptorFactory sparkIamInnerInterceptorFactory() {
        return new DefaultInnerInterceptorFactory(new WebProperties());
    }

    /**
     * apollo授权交互安全端点。
     *
     * @return 处理结果
     */
    @Bean
    public AuthorizationServerSecurityEndpointContributor sparkoAuthorizationInteractionSecurityEndpoints() {
        return () -> java.util.Arrays.asList("/oauth/interactions/**", "/actuator/health");
    }

    /**
     * 客户端资源契约端点（049 号计划增量 1）：进入协议安全链放行范围；
     * 请求边界上下文绑定由 {@code spark-iam.authorization-server.endpoints.additional} 同步登记。
     *
     * @return 处理结果
     */
    @Bean
    public AuthorizationServerSecurityEndpointContributor registeredResourcesContractSecurityEndpoints() {
        return () -> java.util.Collections.singletonList("/oauth/registered-resources");
    }
}
