package com.github.sparkzxl.oauth.administration.authentication.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 租户认证分页资源GeneratedCrud防护测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
class TenantAuthPageAssetGeneratedCrudGuardTest {
    @Test
    void blocksGeneratedCrudRoutesAndAllowsControlledUploadRoute() throws Exception {
        TenantAuthPageAssetGeneratedCrudGuard guard = new TenantAuthPageAssetGeneratedCrudGuard();
        MockHttpServletRequest blocked = new MockHttpServletRequest("POST", "/admin/platform/tenant-auth-page-asset/save");
        MockHttpServletResponse blockedResponse = new MockHttpServletResponse();
        assertThat(guard.preHandle(blocked, blockedResponse, new Object())).isFalse();
        assertThat(blockedResponse.getStatus()).isEqualTo(404);

        MockHttpServletRequest allowed = new MockHttpServletRequest("POST", "/admin/tenant/auth-page-assets");
        MockHttpServletResponse allowedResponse = new MockHttpServletResponse();
        assertThat(guard.preHandle(allowed, allowedResponse, new Object())).isTrue();
        assertThat(allowedResponse.getStatus()).isEqualTo(200);
    }
}
