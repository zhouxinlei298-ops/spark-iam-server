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
 * BFF自服务ApiController测试。
 *
 * <p>覆盖 U4 门禁：{@code /bff/me/**} 会话前置（无会话 401）、路径改写
 * {@code /bff/me/x → /me/x}、非法路径 400；管理面路径不得经自服务代理转发。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class BffSelfServiceApiControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void rewritesBffMeRoutesToDownstreamMeRoutes() throws Exception {
        BffAdminApiClient client = mock(BffAdminApiClient.class);
        BffSelfServiceApiController controller = new BffSelfServiceApiController(new AdminApiProxyApplicationService(client));
        BffSession session = session();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/me/info");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);
        doReturn(ResponseEntity.ok("{}".getBytes(StandardCharsets.UTF_8))).when(client)
                .forward(eq(HttpMethod.GET), eq("/me/info"), eq(null),
                        any(HttpHeaders.class), any(byte[].class), eq(session));

        ResponseEntity<?> result = controller.forwardSelfService(request, new HttpHeaders());

        assertEquals(HttpStatus.OK, result.getStatusCode());
        verify(client).forward(eq(HttpMethod.GET), eq("/me/info"), eq(null),
                any(HttpHeaders.class), any(byte[].class), eq(session));
    }

    @Test
    void rejectsSelfServiceRoutesWithoutBffSessionBeforeDownstreamForwarding() {
        BffAdminApiClient client = mock(BffAdminApiClient.class);
        BffSelfServiceApiController controller = new BffSelfServiceApiController(new AdminApiProxyApplicationService(client));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/me/info");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.forwardSelfService(request, new HttpHeaders()));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
        verify(client, never()).forward(any(), any(), any(), any(), any(), any());
    }

    @Test
    void rejectsNonSelfServicePathsAsBadRequest() {
        BffAdminApiClient client = mock(BffAdminApiClient.class);
        BffSelfServiceApiController controller = new BffSelfServiceApiController(new AdminApiProxyApplicationService(client));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/admin/user/page");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.forwardSelfService(request, new HttpHeaders()));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(client, never()).forward(any(), any(), any(), any(), any(), any());
    }

    private BffSession session() {
        return new BffSession("session-1", identity(), "master-client", "csrf-token", "access-token",
                "refresh-token", "Bearer", java.time.Instant.now().plusSeconds(60),
                java.util.Collections.emptySet(), java.time.Instant.now().plusSeconds(60), "master");
    }

    private com.github.sparkzxl.iam.core.user.AuthenticatedIdentity identity() {
        return new com.github.sparkzxl.iam.core.user.AuthenticatedIdentity(
                new com.github.sparkzxl.iam.core.user.IdentityPrincipal("subject-1", "admin", "管理员",
                        "z***@163.com", "master", java.util.Collections.emptyMap()),
                java.util.Collections.emptySet(), java.time.Instant.now(), java.util.Collections.emptyMap());
    }
}
