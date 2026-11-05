package org.apollo.oauth.bootstrap.config;

import org.apollo.oauth.administration.authentication.infrastructure.security.TenantAuthPageAssetGeneratedCrudGuard;
import org.apollo.oauth.administration.shared.infrastructure.security.IamAdminBearerInterceptor;
import org.apollo.oauth.administration.shared.infrastructure.security.IamSelfServiceInterceptor;
import org.apollo.oauth.administration.shared.infrastructure.security.IamSdkBearerInterceptor;
import org.apollo.oauth.administration.shared.infrastructure.security.ProtectedFieldRevealAuditAdminAccessInterceptor;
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

    private final ObjectProvider<IamAdminBearerInterceptor> iamAdminBearerInterceptor;
    private final ObjectProvider<IamSdkBearerInterceptor> iamSdkBearerInterceptor;
    private final ObjectProvider<IamSelfServiceInterceptor> iamSelfServiceInterceptor;

    /**
     * SpringWebConfiguration构造器。
     *
     * @param iamAdminBearerInterceptor sparkIam管理Bearer拦截器参数
     * @param iamSdkBearerInterceptor   SDK面Bearer拦截器参数
     * @param iamSelfServiceInterceptor 自服务面Bearer拦截器参数
     */
    public SpringWebConfiguration(ObjectProvider<IamAdminBearerInterceptor> iamAdminBearerInterceptor,
                                  ObjectProvider<IamSdkBearerInterceptor> iamSdkBearerInterceptor,
                                  ObjectProvider<IamSelfServiceInterceptor> iamSelfServiceInterceptor) {
        this.iamAdminBearerInterceptor = iamAdminBearerInterceptor;
        this.iamSdkBearerInterceptor = iamSdkBearerInterceptor;
        this.iamSelfServiceInterceptor = iamSelfServiceInterceptor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SeataHandlerInterceptor()).addPathPatterns("/**");
        registry.addInterceptor(new TenantAuthPageAssetGeneratedCrudGuard()).addPathPatterns("/admin/platform/**").order(-110);
        IamAdminBearerInterceptor interceptor = iamAdminBearerInterceptor.getIfAvailable();
        if (interceptor != null) {
            registry.addInterceptor(interceptor).addPathPatterns("/admin/**").order(-100);
        }
        IamSdkBearerInterceptor sdkInterceptor = iamSdkBearerInterceptor.getIfAvailable();
        if (sdkInterceptor != null) {
            registry.addInterceptor(sdkInterceptor).addPathPatterns("/internal/api/v1/**").order(-100);
        }
        IamSelfServiceInterceptor selfServiceInterceptor = iamSelfServiceInterceptor.getIfAvailable();
        if (selfServiceInterceptor != null) {
            registry.addInterceptor(selfServiceInterceptor).addPathPatterns("/me/**").order(-100);
        }
        registry.addInterceptor(new ProtectedFieldRevealAuditAdminAccessInterceptor())
                .addPathPatterns("/admin/protection/reveal-audit/**")
                .order(-90);
    }

}
