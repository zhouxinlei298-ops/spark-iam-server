package com.github.sparkzxl.oauth.bff.infrastructure.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collections;
import com.github.sparkzxl.oauth.bff.infrastructure.context.BffCorrelationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Rest模板BFF管理Api客户端测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
class RestTemplateBffAdminApiClientTest {

    private static final String TENANT_CONTEXT_SECRET = "test-tenant-context-secret";
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void forwardsDownstreamXlsxBytesWithoutContentTypeDeserialization() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        RestTemplateBffAdminApiClient client = client(restTemplate);
        byte[] workbook = {0x50, 0x4b, 0x03, 0x04, 0x00, 0x01};
        HttpHeaders downstreamHeaders = new HttpHeaders();
        downstreamHeaders.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        downstreamHeaders.put("Content-disposition", Collections.singletonList(ContentDisposition.attachment()
                .filename("historical-protected-field-manual-corrections.xlsx").build().toString()));
        server.expect(requestTo("https://admin.example.test/admin/protection/historical-migration/manual-corrections/download"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(workbook, MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                        .headers(downstreamHeaders));

        ResponseEntity<?> response = client.forward(HttpMethod.POST,
                "/admin/protection/historical-migration/manual-corrections/download", null,
                new HttpHeaders(), new byte[0], session());

        assertArrayEquals(workbook, (byte[]) response.getBody());
        assertEquals(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
                response.getHeaders().getContentType());
        assertEquals("historical-protected-field-manual-corrections.xlsx",
                response.getHeaders().getContentDisposition().getFilename());
        server.verify();
    }

    @Test
    void streamsPartUploadWithoutContentLengthWhenUpstreamIsChunked() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        RestTemplateBffAdminApiClient client = client(restTemplate);
        byte[] payload = {1, 2, 3};
        server.expect(requestTo("https://admin.example.test/admin/file_chunk/multipart/part"
                        + "?session=s&part=1&expires=1&sig=x"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(headerDoesNotExist("Content-Length"))
                .andRespond(withSuccess("{\"etag\":\"e1\"}".getBytes(StandardCharsets.UTF_8),
                        MediaType.APPLICATION_JSON));

        ResponseEntity<?> response = client.forwardStreaming(HttpMethod.PUT,
                "/admin/file_chunk/multipart/part", "session=s&part=1&expires=1&sig=x",
                new HttpHeaders(), new java.io.ByteArrayInputStream(payload), -1, session());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        server.verify();
    }

    @Test
    void forwardsDownstreamBinaryBytesWithoutBase64Encoding() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        RestTemplateBffAdminApiClient client = client(restTemplate);
        byte[] binary = {0x00, 0x01, 0x02, (byte) 0xff};
        MediaType contentType = new MediaType("application", "octet-stream", StandardCharsets.UTF_8);
        server.expect(requestTo("https://admin.example.test/admin/export"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(binary, contentType));

        ResponseEntity<?> response = client.forward(HttpMethod.GET, "/admin/export", null,
                new HttpHeaders(), new byte[0], session());

        assertArrayEquals(binary, (byte[]) response.getBody());
        assertEquals(contentType, response.getHeaders().getContentType());
        server.verify();
    }

    @Test
    void translatesDownstreamJsonBytesToJsonNode() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        RestTemplateBffAdminApiClient client = client(restTemplate);
        byte[] json = "{\"code\":200}".getBytes(StandardCharsets.UTF_8);
        HttpHeaders downstreamHeaders = new HttpHeaders();
        downstreamHeaders.setContentType(MediaType.APPLICATION_JSON);
        when(restTemplate.exchange(eq(URI.create("https://admin.example.test/admin/user/list")),
                eq(HttpMethod.POST), org.mockito.ArgumentMatchers.<HttpEntity<byte[]>>any(), eq(byte[].class)))
                .thenReturn(new ResponseEntity<>(json, downstreamHeaders, HttpStatus.OK));

        ResponseEntity<?> response = client.forward(HttpMethod.POST, "/admin/user/list", null,
                new HttpHeaders(), "{}".getBytes(StandardCharsets.UTF_8), session());

        assertEquals(200, ((JsonNode) response.getBody()).get("code").asInt());
        assertEquals(MediaType.APPLICATION_JSON, response.getHeaders().getContentType());
    }

    @Test
    void defaultsMissingResponseContentTypeToBinary() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        RestTemplateBffAdminApiClient client = client(restTemplate);
        byte[] json = "{\"tenantId\":\"tenant-2\"}".getBytes(StandardCharsets.UTF_8);
        when(restTemplate.exchange(eq(URI.create("https://admin.example.test/admin/tenant/getByTenantId?tenantId=tenant-2")),
                eq(HttpMethod.GET), org.mockito.ArgumentMatchers.<HttpEntity<byte[]>>any(), eq(byte[].class)))
                .thenReturn(new ResponseEntity<>(json, new HttpHeaders(), HttpStatus.OK));

        ResponseEntity<?> response = client.forward(HttpMethod.GET, "/admin/tenant/getByTenantId",
                "tenantId=tenant-2", new HttpHeaders(), new byte[0], session());

        assertArrayEquals(json, (byte[]) response.getBody());
        assertEquals(MediaType.APPLICATION_OCTET_STREAM, response.getHeaders().getContentType());
    }

    @Test
    void injectsServerHeldBearerAndFiltersBrowserSensitiveHeaders() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        RestTemplateBffAdminApiClient client = client(restTemplate);
        HttpHeaders sourceHeaders = new HttpHeaders();
        sourceHeaders.set(HttpHeaders.ACCEPT, "application/json");
        sourceHeaders.set(HttpHeaders.CONTENT_TYPE, "application/json");
        sourceHeaders.set("X-Trace-ID", "legacy-trace-123");
        sourceHeaders.set("X-Correlation-ID", "bff-correlation-001");
        sourceHeaders.set(HttpHeaders.AUTHORIZATION, "Bearer browser-token");
        sourceHeaders.set(HttpHeaders.COOKIE, "__Host-apollo-bff=browser-session");
        sourceHeaders.set("X-CSRF-Token", "browser-csrf");
        HttpHeaders downstreamHeaders = new HttpHeaders();
        downstreamHeaders.set(HttpHeaders.CONTENT_TYPE, "application/json");
        downstreamHeaders.add(HttpHeaders.SET_COOKIE, "ignored=value");
        when(restTemplate.exchange(eq(URI.create("https://admin.example.test/admin/user/list?page=1")),
                eq(HttpMethod.POST), org.mockito.ArgumentMatchers.<HttpEntity<byte[]>>any(), eq(byte[].class)))
                .thenReturn(new ResponseEntity<>("{}".getBytes(), downstreamHeaders, HttpStatus.OK));

        ResponseEntity<?> response = client.forward(HttpMethod.POST, "/admin/user/list", "page=1",
                sourceHeaders, "{}".getBytes(), session());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<byte[]>> requestCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq(URI.create("https://admin.example.test/admin/user/list?page=1")),
                eq(HttpMethod.POST), requestCaptor.capture(), eq(byte[].class));
        HttpHeaders outbound = requestCaptor.getValue().getHeaders();
        assertEquals("Bearer access-token", outbound.getFirst(HttpHeaders.AUTHORIZATION));
        assertEquals("bff-correlation-001", outbound.getFirst("X-Correlation-ID"));
        assertNull(outbound.getFirst("tenantId"));
        assertEquals("application/json", outbound.getFirst(HttpHeaders.ACCEPT));
        assertNull(outbound.getFirst(HttpHeaders.COOKIE));
        assertNull(outbound.getFirst("X-CSRF-Token"));
        assertNull(outbound.getFirst("X-Trace-ID"));
        assertNull(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
        assertEquals("application/json", response.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE));
    }

    @Test
    void forwardsBusinessResponseHeadersButFiltersTransportAndSessionHeaders() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        RestTemplateBffAdminApiClient client = client(restTemplate);
        HttpHeaders downstreamHeaders = new HttpHeaders();
        downstreamHeaders.setContentType(MediaType.APPLICATION_JSON);
        downstreamHeaders.set("X-Total-Count", "10");
        downstreamHeaders.set(HttpHeaders.SET_COOKIE, "internal=value");
        downstreamHeaders.set(HttpHeaders.SET_COOKIE2, "internal2=value");
        downstreamHeaders.set(HttpHeaders.CONTENT_LENGTH, "999");
        downstreamHeaders.set(HttpHeaders.TRANSFER_ENCODING, "chunked");
        downstreamHeaders.set(HttpHeaders.CONNECTION, "X-Internal-Hop");
        downstreamHeaders.set("X-Internal-Hop", "hop-header");
        downstreamHeaders.set(BffCorrelationFilter.HEADER_NAME, "downstream-correlation");
        when(restTemplate.exchange(eq(URI.create("https://admin.example.test/admin/user/list")),
                eq(HttpMethod.POST), org.mockito.ArgumentMatchers.<HttpEntity<byte[]>>any(), eq(byte[].class)))
                .thenReturn(new ResponseEntity<>("{\"code\":200}".getBytes(StandardCharsets.UTF_8),
                        downstreamHeaders, HttpStatus.OK));

        ResponseEntity<?> response = client.forward(HttpMethod.POST, "/admin/user/list", null,
                new HttpHeaders(), new byte[0], session());

        assertEquals("10", response.getHeaders().getFirst("X-Total-Count"));
        assertNull(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
        assertNull(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE2));
        assertNull(response.getHeaders().getFirst(HttpHeaders.CONTENT_LENGTH));
        assertNull(response.getHeaders().getFirst(HttpHeaders.TRANSFER_ENCODING));
        assertNull(response.getHeaders().getFirst(HttpHeaders.CONNECTION));
        assertNull(response.getHeaders().getFirst("X-Internal-Hop"));
        assertNull(response.getHeaders().getFirst(BffCorrelationFilter.HEADER_NAME));
    }

    @Test
    void doesNotForwardInvalidOrMultipleCorrelationHeaders() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        RestTemplateBffAdminApiClient client = client(restTemplate);
        HttpHeaders sourceHeaders = new HttpHeaders();
        sourceHeaders.add("X-Correlation-ID", "bad\r\nvalue");
        sourceHeaders.add("X-Correlation-ID", "second-value");
        when(restTemplate.exchange(eq(URI.create("https://admin.example.test/admin/user/list")),
                eq(HttpMethod.GET), org.mockito.ArgumentMatchers.<HttpEntity<byte[]>>any(), eq(byte[].class)))
                .thenReturn(new ResponseEntity<>("{}".getBytes(), HttpStatus.OK));

        client.forward(HttpMethod.GET, "/admin/user/list", null, sourceHeaders, new byte[0], session());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<byte[]>> requestCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq(URI.create("https://admin.example.test/admin/user/list")),
                eq(HttpMethod.GET), requestCaptor.capture(), eq(byte[].class));
        assertNull(requestCaptor.getValue().getHeaders().getFirst("X-Correlation-ID"));
    }

    @Test
    void injectsTenantContextFromTheServerHeldSessionForAMasterUser() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        RestTemplateBffAdminApiClient client = client(restTemplate);
        when(restTemplate.exchange(eq(URI.create("https://admin.example.test/admin/user/list")),
                eq(HttpMethod.GET), org.mockito.ArgumentMatchers.<HttpEntity<byte[]>>any(), eq(byte[].class)))
                .thenReturn(new ResponseEntity<>("{}".getBytes(), HttpStatus.OK));

        client.forward(HttpMethod.GET, "/admin/user/list", null, new HttpHeaders(), new byte[0],
                session(masterIdentity()).withSelectedTenantId("tenant-2"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<byte[]>> requestCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq(URI.create("https://admin.example.test/admin/user/list")),
                eq(HttpMethod.GET), requestCaptor.capture(), eq(byte[].class));
        assertEquals("tenant-2", requestCaptor.getValue().getHeaders().getFirst("tenantId"));
        assertEquals("Bearer access-token", requestCaptor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        assertEquals(com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE,
                requestCaptor.getValue().getHeaders().getFirst(
                        com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature.SOURCE_HEADER));
        assertTrue(com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.bff(TENANT_CONTEXT_SECRET).verify(
                TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE,
                "tenant-2",
                requestCaptor.getValue().getHeaders().getFirst(
                        TenantContextSignature.TIMESTAMP_HEADER),
                "access-token", requestCaptor.getValue().getHeaders().getFirst(
                        TenantContextSignature.SIGNATURE_HEADER)));
    }

    @Test
    void doesNotDelegateWorkTenantForANonMasterUser() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        RestTemplateBffAdminApiClient client = client(restTemplate);
        when(restTemplate.exchange(eq(URI.create("https://admin.example.test/admin/user/list")),
                eq(HttpMethod.GET), org.mockito.ArgumentMatchers.<HttpEntity<byte[]>>any(), eq(byte[].class)))
                .thenReturn(new ResponseEntity<>("{}".getBytes(), HttpStatus.OK));

        // A-09：master 注册但主体不是 master 租户的 master 用户（如公开注册 system 用户被
        // master 客户端认证）——selectedTenantId 即使是 master 也不签工作租户头
        client.forward(HttpMethod.GET, "/admin/user/list", null, new HttpHeaders(), new byte[0],
                session().withSelectedTenantId("tenant-2"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<byte[]>> requestCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq(URI.create("https://admin.example.test/admin/user/list")),
                eq(HttpMethod.GET), requestCaptor.capture(), eq(byte[].class));
        assertEquals("Bearer access-token", requestCaptor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        assertNull(requestCaptor.getValue().getHeaders().getFirst("tenantId"));
        assertNull(requestCaptor.getValue().getHeaders().getFirst(
                com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature.SIGNATURE_HEADER));
    }

    @Test
    void doesNotDelegateTenantContextForANonManagementRegistration() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        RestTemplateBffAdminApiClient client = client(restTemplate);
        when(restTemplate.exchange(eq(URI.create("https://admin.example.test/admin/user/list")),
                eq(HttpMethod.GET), org.mockito.ArgumentMatchers.<HttpEntity<byte[]>>any(), eq(byte[].class)))
                .thenReturn(new ResponseEntity<>("{}".getBytes(), HttpStatus.OK));

        client.forward(HttpMethod.GET, "/admin/user/list", null, new HttpHeaders(), new byte[0],
                new BffSession("session-1", identity(), "other-client", "csrf", "access-token",
                        "refresh-token", "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                        Instant.now().plusSeconds(60), "tenant-2"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<byte[]>> requestCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq(URI.create("https://admin.example.test/admin/user/list")),
                eq(HttpMethod.GET), requestCaptor.capture(), eq(byte[].class));
        assertNull(requestCaptor.getValue().getHeaders().getFirst("tenantId"));
        assertNull(requestCaptor.getValue().getHeaders().getFirst(
                com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature.SIGNATURE_HEADER));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/me/info", "/me/login-logs", "/me/contact/phone",
            "/me/password", "/me/avatar/upload", "/me/passkeys",
            "/me/verification-credentials/recovery-codes", "/admin/personal/info",
            "/admin/personal/login-logs", "/admin/personal/password"})
    void doesNotDelegateWorkTenantForSelfService(String path) {
        RestTemplate restTemplate = mock(RestTemplate.class);
        when(restTemplate.exchange(eq(URI.create("https://admin.example.test" + path)), eq(HttpMethod.POST),
                org.mockito.ArgumentMatchers.<HttpEntity<byte[]>>any(), eq(byte[].class)))
                .thenReturn(new ResponseEntity<>("{}".getBytes(), HttpStatus.OK));
        HttpHeaders incoming = new HttpHeaders();
        incoming.set("tenantId", "forged");
        incoming.set(TenantContextSignature.SIGNATURE_HEADER, "forged");
        client(restTemplate).forward(HttpMethod.POST, path, null, incoming, new byte[0],
                new BffSession("session-1", identity(), OauthConstant.APP_ID_MASTER, "csrf", "access-token",
                        "refresh-token", "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                        Instant.now().plusSeconds(60), "tenant-2"));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<byte[]>> captor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq(URI.create("https://admin.example.test" + path)), eq(HttpMethod.POST),
                captor.capture(), eq(byte[].class));
        assertEquals("Bearer access-token", captor.getValue().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
        assertNull(captor.getValue().getHeaders().getFirst("tenantId"));
        assertNull(captor.getValue().getHeaders().getFirst(TenantContextSignature.SIGNATURE_HEADER));
    }

    private BffSession session() {
        return session(identity());
    }

    private BffSession session(AuthenticatedIdentity identity) {
        return new BffSession("session-1", identity, OauthConstant.APP_ID_MASTER, "csrf", "access-token",
                "refresh-token", "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), null);
    }

    private RestTemplateBffAdminApiClient client(RestTemplate restTemplate) {
        return new RestTemplateBffAdminApiClient(restTemplate, restTemplate,
                URI.create("https://admin.example.test"),
                com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.bff(TENANT_CONTEXT_SECRET), objectMapper);
    }

    private AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(new IdentityPrincipal("subject-1", "alice", "Alice",
                "alice@example.test", null, Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }

    private AuthenticatedIdentity masterIdentity() {
        java.util.Map<String, Object> claims = new java.util.HashMap<>();
        claims.put("userType", "master");
        return new AuthenticatedIdentity(new IdentityPrincipal("subject-1", "alice", "Alice",
                "alice@example.test", OauthConstant.APP_ID_MASTER, Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
    }
}
