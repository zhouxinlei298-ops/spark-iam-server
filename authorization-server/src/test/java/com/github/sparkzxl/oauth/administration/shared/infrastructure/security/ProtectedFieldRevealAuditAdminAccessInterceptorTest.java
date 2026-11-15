package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 保护字段揭示审计管理访问拦截器测试。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
class ProtectedFieldRevealAuditAdminAccessInterceptorTest {

    private final ProtectedFieldRevealAuditAdminAccessInterceptor interceptor =
            new ProtectedFieldRevealAuditAdminAccessInterceptor();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST",
            "/admin/protection/reveal-audit/page");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void tearDown() {
        OauthContextHolder.clear();
    }

    @Test
    void acceptsMasterUserType() throws Exception {
        bindUserType("master");

        assertThat(interceptor.preHandle(request, response, new Object())).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void rejectsNonMasterUserType() throws Exception {
        bindUserType("enterprise");

        assertThat(interceptor.preHandle(request, response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void failsClosedWhenTrustedContextIsMissing() throws Exception {
        assertThat(interceptor.preHandle(request, response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    @Test
    void failsClosedWhenUserTypeIsMissing() throws Exception {
        OauthContextHolder.bindDirect(OauthContext.of("master",
                OauthContext.Source.ADMIN_BEARER));

        assertThat(interceptor.preHandle(request, response, new Object())).isFalse();
        assertThat(response.getStatus()).isEqualTo(403);
    }

    private void bindUserType(String userType) {
        OauthContextHolder.bindDirect(OauthContext.of("master", OauthContext.Source.ADMIN_BEARER)
                .withAttribute("userType", userType));
    }
}
