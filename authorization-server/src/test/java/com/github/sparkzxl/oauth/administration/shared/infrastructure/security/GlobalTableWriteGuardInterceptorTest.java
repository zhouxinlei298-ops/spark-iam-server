package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import javax.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 全局表写守卫单元测试（A-11）。
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class GlobalTableWriteGuardInterceptorTest {

    private final GlobalTableWriteGuardInterceptor interceptor = new GlobalTableWriteGuardInterceptor();

    @AfterEach
    void tearDown() {
        OauthContextHolder.clear();
    }

    @Test
    void platformAdminMayWriteGlobalTables() throws Exception {
        bind("master", "master");

        assertTrue(interceptor.preHandle(post("/admin/platform/oauth-scope/save"),
                new MockHttpServletResponse(), new Object()));
    }

    @Test
    void nonMasterUserTypeIsRejectedOnWrite() throws Exception {
        bind("master", "system");

        assertFalse(allowsWrite());
    }

    @Test
    void nonMasterTenantIsRejectedOnWrite() throws Exception {
        bind("tenant-a", "master");

        assertFalse(allowsWrite());
    }

    @Test
    void missingContextFailsClosedOnWrite() throws Exception {
        assertFalse(allowsWrite());
    }

    @Test
    void readsAreAllowedWithoutAdminChecks() throws Exception {
        bind("tenant-a", "system");

        assertTrue(interceptor.preHandle(get("/admin/platform/oauth-scope/page"),
                new MockHttpServletResponse(), new Object()));
        // POST /page /list /getById 是查询语义（0011 教训），不能按方法误判为写
        assertTrue(interceptor.preHandle(post("/admin/platform/oauth-scope/page"),
                new MockHttpServletResponse(), new Object()));
        assertTrue(interceptor.preHandle(post("/admin/platform/oauth-scope/list"),
                new MockHttpServletResponse(), new Object()));
        assertTrue(interceptor.preHandle(get("/admin/work-order-template/getById?id=1"),
                new MockHttpServletResponse(), new Object()));
    }

    @Test
    void nonQueryPostActionIsStillRejectedForNonAdmin() throws Exception {
        bind("tenant-a", "system");

        MockHttpServletResponse response = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(post("/admin/work-order-template/save"),
                response, new Object()));
        org.junit.jupiter.api.Assertions.assertEquals(HttpServletResponse.SC_FORBIDDEN, response.getStatus());
        assertFalse(interceptor.preHandle(post("/admin/platform/signing-keys/publish"),
                new MockHttpServletResponse(), new Object()));
    }

    private boolean allowsWrite() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        boolean allowed = interceptor.preHandle(post("/admin/work-order-template/save"),
                response, new Object());
        if (!allowed) {
            org.junit.jupiter.api.Assertions.assertEquals(HttpServletResponse.SC_FORBIDDEN, response.getStatus());
        }
        return allowed;
    }

    private void bind(String tenantId, String userType) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("userType", userType);
        attributes.put("actorTenantId", tenantId);
        OauthContext context = OauthContext.of("master", OauthContext.Source.ADMIN_BEARER)
                .withTenantId(TenantId.of(tenantId))
                .withAttributes(attributes);
        OauthContextHolder.bindDirect(context);
    }

    private MockHttpServletRequest post(String path) {
        return request("POST", path);
    }

    private MockHttpServletRequest get(String path) {
        return request("GET", path);
    }

    private MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setContextPath("");
        return request;
    }
}
