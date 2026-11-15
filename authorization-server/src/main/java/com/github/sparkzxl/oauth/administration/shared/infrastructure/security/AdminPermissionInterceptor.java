package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Locale;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 功能级授权拦截器（A-06，2026-11-05）。
 *
 * <p>对标注了 {@link AdminPermission} 的 {@code /admin/**} 写端点执行平台管理员
 * 校验：master 租户 + {@code userType=master}（当前权限模型仅启用
 * {@code PLATFORM_ADMIN} 与 {@code SELF_SERVICE}；{@code userType} 由 admin 边界
 * 从令牌绑定，不读取请求头）。读方法不校验（读授权由 U6 console
 * resource/scope 承载）；未标注端点不在此拦截——由架构门禁反向覆盖。</p>
 *
 * <p>完整 RBAC（权限点→角色映射、TENANT_ADMIN 分层）随多租户管理面（DEFERRED）
 * 启用后接管；本拦截器是声明载体与纵深校验层。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
public class AdminPermissionInterceptor implements HandlerInterceptor {

    private static final String MASTER_USER_TYPE = "master";

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        AdminPermission permission = handlerPermission(handler);
        if (permission == null) {
            return true;
        }
        OauthContext context = OauthContextHolder.current().orElse(null);
        if (context == null || !isPlatformAdmin(context)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        return true;
    }

    private AdminPermission handlerPermission(Object handler) {
        if (!(handler instanceof org.springframework.web.method.HandlerMethod)) {
            return null;
        }
        Method method = ((org.springframework.web.method.HandlerMethod) handler).getMethod();
        return AnnotationUtils.findAnnotation(method, AdminPermission.class);
    }

    private boolean isPlatformAdmin(OauthContext context) {
        if (!MASTER_USER_TYPE.equals(context.attribute("userType"))) {
            return false;
        }
        // 管理员租户（身份租户=master）用户可跨工作租户操作；工作租户只决定数据范围。
        Object actorTenantId = context.attribute("actorTenantId");
        return actorTenantId != null && OauthConstant.APP_ID_MASTER.equals(String.valueOf(actorTenantId));
    }
}
