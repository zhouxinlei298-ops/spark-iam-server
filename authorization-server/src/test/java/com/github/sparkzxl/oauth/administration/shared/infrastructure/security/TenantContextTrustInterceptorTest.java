package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tenant 上下文信任拦截器单元测试（A-03）。
 *
 * <p>模拟 {@code BootContextFilter} 已把 {@code tenantId} 头写入 ThreadLocal
 * （预置 victim），断言不可信路由被清空（fail-closed）、admin 边界路由保留
 * （由 {@code IamAdminBearerInterceptor} 验签覆写）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class TenantContextTrustInterceptorTest {

    private final TenantContextTrustInterceptor interceptor = new TenantContextTrustInterceptor();

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/oauth/token",
            "/.well-known/openid-configuration",
            "/me/info",
            "/internal/api/v1/users:page",
            "/330300/registration/start",
            "/master/auth/login/policy",
            "/health/probe",
            "/undeclared/route",
            "/administer/not-admin-prefix"})
    void clearsUntrustedTenantHeader(String path) throws Exception {
        RequestLocalContextHolder.setTenantId("victim");

        interceptor.preHandle(request(path, ""), new MockHttpServletResponse(), new Object());

        assertEquals("", RequestLocalContextHolder.getTenantId(),
                "不可信路由的 tenantId 头必须在进入业务前失效: " + path);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/admin",
            "/admin/user/page",
            "/password-security/list",
            "/user-role-relation/batch",
            "/social-provider-secret-audit/page"})
    void keepsTenantHeaderForAdminBoundaryRoutes(String path) throws Exception {
        RequestLocalContextHolder.setTenantId("victim");

        interceptor.preHandle(request(path, ""), new MockHttpServletResponse(), new Object());

        assertEquals("victim", RequestLocalContextHolder.getTenantId(),
                "admin 边界路由保留头，由 admin 拦截器验签覆写: " + path);
    }

    @Test
    void clearsTenantHeaderAfterStrippingContextPath() throws Exception {
        RequestLocalContextHolder.setTenantId("victim");

        interceptor.preHandle(request("/oauth/token", "/app"), new MockHttpServletResponse(), new Object());

        assertEquals("", RequestLocalContextHolder.getTenantId());
    }

    private MockHttpServletRequest request(String path, String contextPath) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setContextPath(contextPath);
        return request;
    }
}
