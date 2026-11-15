package com.github.sparkzxl.oauth.administration.authentication.infrastructure.security;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * <p>
 * 生成的通用 CRUD 可绕过上传校验，认证页资产只允许受控上传接口。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-04 15:55:15
 */
public class TenantAuthPageAssetGeneratedCrudGuard implements HandlerInterceptor {
    private static final String BLOCKED_PREFIX = "/admin/platform/tenant-auth-page-asset";

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String uri = request.getRequestURI();
        if (uri != null && (BLOCKED_PREFIX.equals(uri) || uri.startsWith(BLOCKED_PREFIX + "/"))) {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            return false;
        }
        return true;
    }
}
