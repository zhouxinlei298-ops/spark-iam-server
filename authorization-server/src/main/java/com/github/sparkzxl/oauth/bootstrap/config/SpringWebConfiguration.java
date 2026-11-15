package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.oauth.administration.authentication.infrastructure.security.TenantAuthPageAssetGeneratedCrudGuard;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.AdminPermissionInterceptor;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.GlobalTableRegistry;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.GlobalTableWriteGuardInterceptor;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.IamAdminBearerInterceptor;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.IamSelfServiceInterceptor;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.IamSdkBearerInterceptor;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.ProtectedFieldRevealAuditAdminAccessInterceptor;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.TenantContextTrustInterceptor;
import com.github.sparkzxl.oauth.bootstrap.interceptor.SeataHandlerInterceptor;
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
    private final ObjectProvider<TenantContextTrustInterceptor> tenantContextTrustInterceptor;

    /**
     * SpringWebConfiguration构造器。
     *
     * @param iamAdminBearerInterceptor   sparkIam管理Bearer拦截器参数
     * @param iamSdkBearerInterceptor     SDK面Bearer拦截器参数
     * @param iamSelfServiceInterceptor   自服务面Bearer拦截器参数
     * @param tenantContextTrustInterceptor 租户上下文信任拦截器参数
     */
    public SpringWebConfiguration(ObjectProvider<IamAdminBearerInterceptor> iamAdminBearerInterceptor,
                                  ObjectProvider<IamSdkBearerInterceptor> iamSdkBearerInterceptor,
                                  ObjectProvider<IamSelfServiceInterceptor> iamSelfServiceInterceptor,
                                  ObjectProvider<TenantContextTrustInterceptor> tenantContextTrustInterceptor) {
        this.iamAdminBearerInterceptor = iamAdminBearerInterceptor;
        this.iamSdkBearerInterceptor = iamSdkBearerInterceptor;
        this.iamSelfServiceInterceptor = iamSelfServiceInterceptor;
        this.tenantContextTrustInterceptor = tenantContextTrustInterceptor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SeataHandlerInterceptor()).addPathPatterns("/**");
        TenantContextTrustInterceptor trustInterceptor = tenantContextTrustInterceptor.getIfAvailable();
        if (trustInterceptor != null) {
            // A-03（2026-11-05）：tenantId 请求头只允许 admin 边界路由保留（验签覆写），
            // 其余路由先于一切边界拦截器清空，防未认证头伪造租户。
            registry.addInterceptor(trustInterceptor).addPathPatterns("/**").order(-200);
        }
        registry.addInterceptor(new TenantAuthPageAssetGeneratedCrudGuard()).addPathPatterns("/admin/platform/**").order(-110);
        IamAdminBearerInterceptor interceptor = iamAdminBearerInterceptor.getIfAvailable();
        if (interceptor != null) {
            // A-02（2026-11-05）：三个历史裸前缀并入同一 Bearer 边界（/openapi/sms 已下线）；
            // 未挂拦截器的裸前缀一律视为越界，不得复制该形态。
            registry.addInterceptor(interceptor).addPathPatterns("/admin/**", "/password-security/**",
                    "/user-role-relation/**", "/social-provider-secret-audit/**").order(-100);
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
        // A-11（2026-11-05）：ignore-table 全局表的写操作要求平台管理员（master 租户 + userType=master），
        // 路径清单与 GlobalTableRegistry 同源；RBAC（A-06/U8）落地后由权限点接管
        registry.addInterceptor(new GlobalTableWriteGuardInterceptor())
                .addPathPatterns(GlobalTableRegistry.protectedBasePaths())
                .order(-95);
        // A-06（2026-11-05）：功能级权限点拦截器——已标注 @AdminPermission 的写端点
        // 执行平台管理员纵深校验；未标注端点不在此拦（反向由架构门禁覆盖）
        registry.addInterceptor(new AdminPermissionInterceptor())
                .addPathPatterns("/admin/**")
                .order(-85);
    }

}
