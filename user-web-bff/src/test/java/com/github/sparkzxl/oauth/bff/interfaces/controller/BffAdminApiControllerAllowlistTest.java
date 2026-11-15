package com.github.sparkzxl.oauth.bff.interfaces.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import com.github.sparkzxl.oauth.bff.application.service.AdminApiProxyApplicationService;
import com.github.sparkzxl.oauth.bff.infrastructure.api.BffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.security.ApolloWebBffAuthenticationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * BFF管理ApiController allowlist 测试（A-25）。
 *
 * <p>覆盖收窄语义：登记 console 路径照常转发；SDK 面/自服务别名/未登记前缀 →
 * <b>404</b>（不暴露路由存在性）；格式错误仍 400。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class BffAdminApiControllerAllowlistTest {

    @Test
    void forwardsRegisteredConsoleRoute() throws Exception {
        BffAdminApiClient client = mock(BffAdminApiClient.class);
        BffAdminApiController controller = new BffAdminApiController(new AdminApiProxyApplicationService(client));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/admin/user/page");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session());
        doReturn(ResponseEntity.ok("{}".getBytes(StandardCharsets.UTF_8))).when(client)
                .forward(eq(HttpMethod.POST), eq("/admin/user/page"), eq(null),
                        any(HttpHeaders.class), any(byte[].class), any(BffSession.class));

        assertEquals(HttpStatus.OK, controller.forward(request, new HttpHeaders()).getStatusCode());
        verify(client).forward(eq(HttpMethod.POST), eq("/admin/user/page"), eq(null),
                any(HttpHeaders.class), any(byte[].class), any(BffSession.class));
    }

    @Test
    void retiredSdkAndSelfServiceRoutesReturnNotFound() {
        BffAdminApiClient client = mock(BffAdminApiClient.class);
        BffAdminApiController controller = new BffAdminApiController(new AdminApiProxyApplicationService(client));
        for (String uri : new String[]{"/bff/admin/api/v1/users:page", "/bff/admin/personal/info",
                "/bff/admin/unknown-resource/page"}) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
            request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session());

            ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                    () -> controller.forward(request, new HttpHeaders()));
            assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, exception.getStatus(), uri);
        }
        verify(client, never()).forward(any(), any(), any(), any(), any(), any());
    }

    private BffSession session() {
        return new BffSession("session-1", identity(), "master-client", "csrf-token", "access-token",
                "refresh-token", "Bearer", java.time.Instant.now().plusSeconds(60),
                java.util.Collections.emptySet(), java.time.Instant.now().plusSeconds(60), "master");
    }

    private com.github.sparkzxl.iam.core.user.AuthenticatedIdentity identity() {
        java.util.Map<String, Object> claims = new java.util.HashMap<>();
        claims.put("userType", "master");
        return new com.github.sparkzxl.iam.core.user.AuthenticatedIdentity(
                new com.github.sparkzxl.iam.core.user.IdentityPrincipal("subject-1", "admin", "管理员",
                        "z***@163.com", "master", java.util.Collections.emptyMap()),
                java.util.Collections.emptySet(), java.time.Instant.now(), claims);
    }
}
