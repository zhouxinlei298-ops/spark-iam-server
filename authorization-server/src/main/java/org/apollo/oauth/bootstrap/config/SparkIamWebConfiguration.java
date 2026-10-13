package org.apollo.oauth.bootstrap.config;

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
    public AuthorizationServerSecurityEndpointContributor apolloAuthorizationInteractionSecurityEndpoints() {
        return () -> java.util.Arrays.asList("/oauth/interactions/**", "/actuator/health");
    }
}
