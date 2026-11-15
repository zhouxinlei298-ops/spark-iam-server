package com.github.sparkzxl.oauth.bff.infrastructure.config;

import javax.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.multipart.MultipartResolver;
import org.springframework.web.multipart.support.StandardServletMultipartResolver;

/**
 * BFF管理ProxyMultipart配置。
 *
 * @author zhouxinlei
 * @since 2026-09-23
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "spark-iam.bff", name = "enabled", havingValue = "true")
public class BffAdminProxyMultipartConfiguration {

    /**
     * Multipart解析器。
     *
     * @param multipartProperties MultipartProperties参数
     * @return 处理结果
     */
    @Bean
    public MultipartResolver multipartResolver(MultipartProperties multipartProperties) {
        StandardServletMultipartResolver resolver = new AdminProxyAwareStandardServletMultipartResolver();
        resolver.setResolveLazily(multipartProperties.isResolveLazily());
        return resolver;
    }

    /**
     * 管理ProxyAwareStandardServletMultipart解析器。
     *
     * @author zhouxinlei
     * @since 2026-09-23
     */
    static class AdminProxyAwareStandardServletMultipartResolver
            extends StandardServletMultipartResolver {

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean isMultipart(HttpServletRequest request) {
            return !isBffAdminProxyRequest(request) && super.isMultipart(request);
        }

        private boolean isBffAdminProxyRequest(HttpServletRequest request) {
            if (request == null) {
                return false;
            }
            String contextPath = request.getContextPath() == null ? "" : request.getContextPath();
            return request.getRequestURI().startsWith(contextPath + "/bff/admin/");
        }
    }
}
