package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 保护字段揭示审计管理访问拦截器。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
public class ProtectedFieldRevealAuditAdminAccessInterceptor implements HandlerInterceptor {

    private static final String MASTER_USER_TYPE = "master";

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String userType = OauthContextHolder.current()
                .map(this::actorUserType)
                .orElse(null);
        if (!MASTER_USER_TYPE.equals(userType)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        return true;
    }

    private String actorUserType(OauthContext context) {
        return context.attribute("userType");
    }
}
