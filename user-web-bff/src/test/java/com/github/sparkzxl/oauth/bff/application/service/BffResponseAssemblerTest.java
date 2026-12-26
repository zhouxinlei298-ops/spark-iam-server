package com.github.sparkzxl.oauth.bff.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.net.URI;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import com.github.sparkzxl.oauth.bff.infrastructure.api.BffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * BFF响应Assembler测试。
 *
 * @author zhouxinlei
 * @since 2026-09-16
 */
class BffResponseAssemblerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void requestsPersonalIdentityAsJsonToAvoidCborContentNegotiation() throws Exception {
        BffAdminApiClient adminApiClient = personalInfoClient(personalInfoEnvelope());
        BffResponseAssembler assembler = assembler(adminApiClient);

        assembler.sessionBody(identity(), session(), true);

        ArgumentCaptor<HttpHeaders> headers = ArgumentCaptor.forClass(HttpHeaders.class);
        verify(adminApiClient).forward(eq(HttpMethod.GET), eq("/me/info"), isNull(),
                headers.capture(), any(byte[].class), any(BffSession.class));
        assertEquals(Collections.singletonList(MediaType.APPLICATION_JSON), headers.getValue().getAccept());
    }

    @Test
    void mergesPersonalIdentityFromTheAdminJsonEnvelope() throws Exception {
        BffResponseAssembler assembler = assembler(personalInfoClient(personalInfoEnvelope()));

        Map<String, Object> body = assembler.sessionBody(identity(), session(), true);

        assertEquals("1248084109452902400", body.get("sub"));
        assertEquals("U-1001", body.get("userCode"));
        assertEquals("2026-01-01 08:00:00", body.get("createdAt"));
        assertEquals("188****0664", body.get("phoneNumber"));
        assertEquals("master", body.get("tenantId"));
        assertEquals("admin", body.get("preferred_username"));
        assertFalse(body.containsKey("username"));
    }

    /**
     * 回调声明里没有 preferred_username 时，认证主体上的用户名为空；
     * 登录账号回退到个人资料里的 username，会话体仍然只暴露 preferred_username。
     */
    @Test
    void fallsBackToTheProfileUsernameWhenTheIdentityHasNoUsername() throws Exception {
        BffResponseAssembler assembler = assembler(personalInfoClient(personalInfoEnvelope()));

        Map<String, Object> body = assembler.sessionBody(identity(null), session(), true);

        assertEquals("admin", body.get("preferred_username"));
        assertFalse(body.containsKey("username"));
    }

    @Test
    void leavesPreferredUsernameEmptyWhenNeitherIdentityNorProfileHasOne() throws Exception {
        String envelope = "{\"code\":200,\"message\":\"success\",\"success\":true,"
                + "\"result\":{\"id\":\"1\",\"tenantId\":\"master\"}}";
        BffResponseAssembler assembler = assembler(personalInfoClient(envelope));

        Map<String, Object> body = assembler.sessionBody(identity(null), session(), true);

        assertTrue(body.containsKey("preferred_username"));
        assertNull(body.get("preferred_username"));
    }

    /**
     * 个人资料失败一律不组装会话体：区分 401/500 由会话层统一处理，装配层只负责 fail-closed。
     */
    @Test
    void neverAssemblesASessionBodyWhenTheAdminEnvelopeReportsFailure() throws Exception {
        String envelope = "{\"code\":401,\"message\":\"用户登录已过期\",\"success\":false,"
                + "\"errorMessage\":\"登录用户不存在\"}";
        BffResponseAssembler assembler = assembler(personalInfoClient(envelope, HttpStatus.OK));

        assertThrows(IllegalStateException.class,
                () -> assembler.sessionBody(identity(), session(), true));
    }

    @Test
    void neverAssemblesASessionBodyWhenTheAdminRequestFails() throws Exception {
        BffResponseAssembler assembler = assembler(personalInfoClient("{}", HttpStatus.INTERNAL_SERVER_ERROR));

        assertThrows(IllegalStateException.class,
                () -> assembler.sessionBody(identity(), session(), true));
    }

    @Test
    void neverAssemblesASessionBodyWhenTheAdminEnvelopeIsNotParseable() throws Exception {
        BffResponseAssembler assembler = assembler(personalInfoClient("\"not-an-envelope\"", HttpStatus.OK));

        assertThrows(IllegalStateException.class,
                () -> assembler.sessionBody(identity(), session(), true));
    }

    private BffAdminApiClient personalInfoClient(String payload) throws Exception {
        return personalInfoClient(payload, HttpStatus.OK);
    }

    private BffAdminApiClient personalInfoClient(String payload, HttpStatus status) throws Exception {
        BffAdminApiClient adminApiClient = mock(BffAdminApiClient.class);
        HttpHeaders downstreamHeaders = new HttpHeaders();
        downstreamHeaders.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<?> response = new ResponseEntity<>(objectMapper.readTree(payload),
                downstreamHeaders, status);
        doReturn(response).when(adminApiClient).forward(any(HttpMethod.class), any(String.class), any(),
                any(HttpHeaders.class), any(byte[].class), any(BffSession.class));
        return adminApiClient;
    }

    private String personalInfoEnvelope() {
        return "{\"code\":200,\"message\":\"success\",\"success\":true,\"result\":{\"id\":1248084109452902400,"
                + "\"userCode\":\"U-1001\",\"username\":\"admin\",\"phoneNumber\":\"188****0664\","
                + "\"tenantId\":\"master\",\"createdAt\":\"2026-01-01 08:00:00\"}}";
    }

    private BffResponseAssembler assembler(BffAdminApiClient adminApiClient) {
        BffProperties properties = new BffProperties();
        properties.setEnabled(true);
        DeploymentContract contract = new DeploymentContract("https://console.example.com",
                "http://127.0.0.1:8701", "https://console.example.com/api");
        return new BffResponseAssembler(properties, adminApiClient, objectMapper, contract);
    }

    private BffSession session() {
        return new BffSession("session-1", identity(), "master-client", "csrf-token", "access-token",
                "refresh-token", "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), null);
    }

    private AuthenticatedIdentity identity() {
        return identity("admin");
    }

    private AuthenticatedIdentity identity(String username) {
        Map<String, Object> claims = new java.util.LinkedHashMap<>();
        claims.put("phone_number", "188****0664");
        return new AuthenticatedIdentity(
                new IdentityPrincipal("1248084109452902400", username, "管理员", "z***@163.com",
                        "master", Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
    }
}
