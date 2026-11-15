package com.github.sparkzxl.oauth.bff.infrastructure.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BFF管理ProxyMultipart配置测试。
 *
 * @author zhouxinlei
 * @since 2026-09-23
 */
class BffAdminProxyMultipartConfigurationTest {

    @Test
    void ignoresMultipartParsingForBffAdminProxyRoutes() {
        BffAdminProxyMultipartConfiguration.AdminProxyAwareStandardServletMultipartResolver resolver =
                new BffAdminProxyMultipartConfiguration.AdminProxyAwareStandardServletMultipartResolver();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/admin/menu/import");
        request.setContentType(MediaType.MULTIPART_FORM_DATA_VALUE);

        assertFalse(resolver.isMultipart(request));
    }

    @Test
    void keepsMultipartParsingForAdministrationRoutes() {
        BffAdminProxyMultipartConfiguration.AdminProxyAwareStandardServletMultipartResolver resolver =
                new BffAdminProxyMultipartConfiguration.AdminProxyAwareStandardServletMultipartResolver();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/menu/import");
        request.setContentType(MediaType.MULTIPART_FORM_DATA_VALUE);

        assertTrue(resolver.isMultipart(request));
    }
}
