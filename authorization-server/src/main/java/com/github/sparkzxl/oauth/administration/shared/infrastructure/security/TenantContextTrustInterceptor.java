package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.io.IOException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.sharedkernel.security.TenantContextTrustPolicy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Tenant 上下文信任拦截器（A-03，2026-11-05）。
 *
 * <p>注册于 {@code /**}（order -200，先于一切边界拦截器）：sparkzxl
 * {@code BootContextFilter} 已把 {@code tenantId} 请求头写入 ThreadLocal，
 * 本拦截器对不可信路由清空该值（{@code setTenantId(null)} 落空串，
 * 下游租户校验与 MyBatis-Plus 租户条件随之 fail-closed），使租户只能来自
 * 已认证身份、BFF 会话、协议上下文、路径租户或签名 BFF 头。</p>
 *
 * <p>保留头集合见 {@link TenantContextTrustPolicy#keepsTenantHeader(String)}——
 * 这些路径由 {@code IamAdminBearerInterceptor}（order -100）验签后覆写上下文。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class TenantContextTrustInterceptor implements HandlerInterceptor {

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (path != null && StringUtils.isNotEmpty(contextPath) && path.startsWith(contextPath + "/")) {
            path = path.substring(contextPath.length());
        }
        if (!TenantContextTrustPolicy.keepsTenantHeader(path)) {
            // BootContextFilter 的头值在此失效；后续由各边界拦截器以可信来源覆写
            RequestLocalContextHolder.setTenantId(null);
        }
        return true;
    }
}
