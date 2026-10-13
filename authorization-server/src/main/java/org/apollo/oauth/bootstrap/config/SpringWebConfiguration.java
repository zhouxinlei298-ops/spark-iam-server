package org.apollo.oauth.bootstrap.config;

import org.apollo.oauth.administration.platform.infrastructure.security.TenantAuthPageAssetGeneratedCrudGuard;
import org.apollo.oauth.administration.shared.infrastructure.security.ProtectedFieldRevealAuditAdminAccessInterceptor;
import org.apollo.oauth.administration.shared.infrastructure.security.SparkIamAdminBearerInterceptor;
import org.apollo.oauth.bootstrap.interceptor.SeataHandlerInterceptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * spring webmvc 环境配置
 *
 * @author zhouxinlei
 * @since 2023-12-15 15:58:17
 */
@Configuration
@ConditionalOnWebApplication
public class SpringWebConfiguration implements WebMvcConfigurer {

    private final ObjectProvider<SparkIamAdminBearerInterceptor> sparkIamAdminBearerInterceptor;

    /**
     * SpringWebConfiguration构造器。
     *
     * @param sparkIamAdminBearerInterceptor sparkIam管理Bearer拦截器参数
     */
    public SpringWebConfiguration(ObjectProvider<SparkIamAdminBearerInterceptor> sparkIamAdminBearerInterceptor) {
        this.sparkIamAdminBearerInterceptor = sparkIamAdminBearerInterceptor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SeataHandlerInterceptor()).addPathPatterns("/**");
        registry.addInterceptor(new TenantAuthPageAssetGeneratedCrudGuard()).addPathPatterns("/admin/platform/**").order(-110);
        SparkIamAdminBearerInterceptor interceptor = sparkIamAdminBearerInterceptor.getIfAvailable();
        if (interceptor != null) {
            registry.addInterceptor(interceptor).addPathPatterns("/admin/**").order(-100);
        }
        registry.addInterceptor(new ProtectedFieldRevealAuditAdminAccessInterceptor())
                .addPathPatterns("/admin/protection/reveal-audit/**")
                .order(-90);
    }

}
