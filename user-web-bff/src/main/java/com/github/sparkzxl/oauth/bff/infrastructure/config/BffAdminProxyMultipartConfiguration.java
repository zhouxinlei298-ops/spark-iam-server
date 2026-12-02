package com.github.sparkzxl.oauth.bff.infrastructure.config;

import javax.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.multipart.MultipartResolver;
import org.springframework.web.multipart.support.StandardServletMultipartResolver;

/**
 * BFF代理面Multipart配置。
 *
 * <p>{@code /bff/admin/**} 与 {@code /bff/me/**} 都是原始字节透传的代理面：控制器读取
 * {@code request.getInputStream()} 转发下游。若 DispatcherServlet 在此之前把 multipart
 * 请求包装解析，Tomcat 输入流即被消费，透传出去的是空 body，下游按零个 part 绑定
 * {@code MultipartFile} 得到 null（2026-12-02 头像上传回归即此因：守护只覆盖了
 * {@code /bff/admin/}，自服务面漏防）。因此对整个 {@code /bff/} 前缀跳过 multipart
 * 解析；BFF 自身非代理端点均为 JSON/form 契约，不消费 multipart part，不受影响。</p>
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
     * BFF代理面AwareStandardServletMultipart解析器。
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
            return !isBffProxyRequest(request) && super.isMultipart(request);
        }

        private boolean isBffProxyRequest(HttpServletRequest request) {
            if (request == null) {
                return false;
            }
            String contextPath = request.getContextPath() == null ? "" : request.getContextPath();
            return request.getRequestURI().startsWith(contextPath + "/bff/");
        }
    }
}
