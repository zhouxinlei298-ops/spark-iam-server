package org.apollo.oauth.bff.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Instant;
import java.util.Collections;
import org.apollo.oauth.bff.infrastructure.api.BffAdminApiClient;
import org.apollo.oauth.bff.infrastructure.security.BffSession;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * 管理ApiProxy应用服务测试。
 *
 * @author zhouxinlei
 * @since 2026-09-17
 */
class AdminApiProxyApplicationServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final BffAdminApiClient adminApiClient = mock(BffAdminApiClient.class);
    private final AdminApiProxyApplicationService service = new AdminApiProxyApplicationService(adminApiClient);

    @Test
    void requestsTheContextTenantAsJsonToAvoidCborContentNegotiation() throws Exception {
        doReturn(ResponseEntity.ok(objectMapper.readTree("{\"code\":200,\"result\":{\"tenantId\":\"tenant-2\"}}")))
                .when(adminApiClient).forward(any(HttpMethod.class), any(String.class), any(),
                        any(HttpHeaders.class), any(byte[].class), any(BffSession.class));

        service.contextTenant(session(), "tenant-2");

        ArgumentCaptor<HttpHeaders> headers = ArgumentCaptor.forClass(HttpHeaders.class);
        verify(adminApiClient).forward(eq(HttpMethod.GET), eq("/admin/tenant/getByTenantId"),
                eq("tenantId=tenant-2"), headers.capture(), any(byte[].class), any(BffSession.class));
        assertEquals(Collections.singletonList(MediaType.APPLICATION_JSON), headers.getValue().getAccept());
    }

    @Test
    void forwardsTheDownstreamStatusAndBodyOfTheContextTenant() throws Exception {
        HttpHeaders downstreamHeaders = new HttpHeaders();
        downstreamHeaders.setContentType(MediaType.APPLICATION_JSON);
        doReturn(new ResponseEntity<>(objectMapper.readTree("{\"code\":200,\"result\":{\"tenantId\":\"tenant-2\"}}"),
                downstreamHeaders, HttpStatus.OK))
                .when(adminApiClient).forward(any(HttpMethod.class), any(String.class), any(),
                        any(HttpHeaders.class), any(byte[].class), any(BffSession.class));

        ResponseEntity<?> response = service.contextTenant(session(), "tenant-2");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("tenant-2", ((com.fasterxml.jackson.databind.JsonNode) response.getBody())
                .get("result").get("tenantId").asText());
    }

    private BffSession session() {
        return new BffSession("session-1", identity(), "master-client", "csrf-token", "access-token",
                "refresh-token", "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), "tenant-2");
    }

    private AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(new IdentityPrincipal("subject-1", "admin", "管理员",
                "z***@163.com", "master", Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }
}
