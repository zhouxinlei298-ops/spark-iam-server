package com.github.sparkzxl.oauth.bff.interfaces.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collections;
import com.github.sparkzxl.oauth.bff.application.service.AdminApiProxyApplicationService;
import com.github.sparkzxl.oauth.bff.infrastructure.api.BffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.security.ApolloWebBffAuthenticationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * BFF管理ApiController测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
class BffAdminApiControllerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void forwardsSigningKeyManagementRoutesToFixedAdministrationPath() throws Exception {
        BffAdminApiClient client = mock(BffAdminApiClient.class);
        BffAdminApiController controller = controller(client);
        BffSession session = session();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/admin/platform/signing-keys/publish");
        request.setContentType("application/json");
        request.setContent("{}".getBytes());
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);
        doReturn(ResponseEntity.ok("{}".getBytes(StandardCharsets.UTF_8))).when(client)
                .forward(eq(HttpMethod.POST), eq("/admin/platform/signing-keys/publish"), eq(null),
                        any(HttpHeaders.class), any(byte[].class), eq(session));

        ResponseEntity<?> result = controller.forward(request, new HttpHeaders());

        assertEquals(HttpStatus.OK, result.getStatusCode());
        verify(client).forward(eq(HttpMethod.POST), eq("/admin/platform/signing-keys/publish"), eq(null),
                any(HttpHeaders.class), any(byte[].class), eq(session));
    }

    @Test
    void rejectsSigningKeyManagementWithoutBffSessionBeforeDownstreamForwarding() {
        BffAdminApiClient client = mock(BffAdminApiClient.class);
        BffAdminApiController controller = controller(client);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/admin/platform/signing-keys");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.forward(request, new HttpHeaders()));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
        verify(client, never()).forward(any(HttpMethod.class), any(String.class), any(),
                any(HttpHeaders.class), any(byte[].class), any(BffSession.class));
    }

    @Test
    void forwardsOnlyFixedAdminPathWithBffSession() throws Exception {
        BffAdminApiClient client = mock(BffAdminApiClient.class);
        BffAdminApiController controller = controller(client);
        BffSession session = session();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/admin/user/list");
        request.setQueryString("page=1");
        request.setContentType("application/json");
        request.setContent("{}".getBytes());
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);
        doReturn(new ResponseEntity<>(objectMapper.readTree("{\"code\":200}"), jsonHeaders(), HttpStatus.OK))
                .when(client).forward(eq(HttpMethod.POST), eq("/admin/user/list"), eq("page=1"),
                        any(HttpHeaders.class), any(byte[].class), eq(session));

        ResponseEntity<?> result = controller.forward(request, new HttpHeaders());

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(200, ((JsonNode) result.getBody()).get("code").asInt());
        ArgumentCaptor<byte[]> body = forClass(byte[].class);
        verify(client).forward(eq(HttpMethod.POST), eq("/admin/user/list"), eq("page=1"),
                any(HttpHeaders.class), body.capture(), eq(session));
        assertArrayEquals("{}".getBytes(), body.getValue());
    }

    @Test
    void rejectsRequestsWithoutBffSession() {
        BffAdminApiController controller = controller(mock(BffAdminApiClient.class));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/bff/admin/user/list");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.forward(request, new HttpHeaders()));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
    }

    @Test
    void writesJsonAndBytesSeparatelyWhenJacksonIsTheFirstMvcConverter() throws Exception {
        BffAdminApiClient client = mock(BffAdminApiClient.class);
        BffAdminApiController controller = controller(client);
        BffSession session = session();
        JsonNode json = objectMapper.readTree("{\"code\":200}");
        doReturn(new ResponseEntity<>(json, jsonHeaders(), HttpStatus.OK)).when(client)
                .forward(eq(HttpMethod.POST), eq("/admin/user/list"), eq(null), any(HttpHeaders.class),
                        any(byte[].class), eq(session));

        MockMvc mockMvc = mockMvcWithJacksonFirst(controller);
        mockMvc.perform(authorizedJsonPost(session))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().string("{\"code\":200}"));

        byte[] csv = "tenant-id,subject-id\r\n".getBytes(StandardCharsets.UTF_8);
        HttpHeaders csvHeaders = new HttpHeaders();
        csvHeaders.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        doReturn(new ResponseEntity<>(csv, csvHeaders, HttpStatus.OK)).when(client)
                .forward(eq(HttpMethod.POST), eq("/admin/user/list"), eq(null), any(HttpHeaders.class),
                        any(byte[].class), eq(session));

        mockMvc.perform(authorizedJsonPost(session))
                .andExpect(status().isOk())
                .andExpect(content().string("tenant-id,subject-id\r\n"));
    }

    @Test
    void returnsApiClientTranslatedResponseWithoutRewritingIt() throws Exception {
        BffAdminApiClient client = mock(BffAdminApiClient.class);
        BffAdminApiController controller = controller(client);
        BffSession session = session();
        byte[] body = {0x00, 0x01, (byte) 0xff};
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        doReturn(new ResponseEntity<>(body, headers, HttpStatus.OK)).when(client)
                .forward(eq(HttpMethod.POST), eq("/admin/user/list"), eq(null), any(HttpHeaders.class),
                        any(byte[].class), eq(session));

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/bff/admin/user/list");
        request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);

        ResponseEntity<?> result = controller.forward(request, new HttpHeaders());

        assertEquals(MediaType.APPLICATION_OCTET_STREAM, result.getHeaders().getContentType());
        assertArrayEquals(body, (byte[]) result.getBody());
    }

    private BffAdminApiController controller(BffAdminApiClient client) {
        return new BffAdminApiController(new AdminApiProxyApplicationService(client));
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private org.springframework.test.web.servlet.RequestBuilder authorizedJsonPost(BffSession session) {
        return post("/bff/admin/user/list")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}")
                .with(request -> {
                    request.setAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE, session);
                    return request;
                });
    }

    private MockMvc mockMvcWithJacksonFirst(BffAdminApiController controller) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper),
                        new ByteArrayHttpMessageConverter())
                .build();
    }

    private BffSession session() {
        return new BffSession("session-1", identity(), "spark-user-web", "csrf", "access-token",
                "refresh-token", "Bearer", Instant.now().plusSeconds(60), Collections.emptySet(),
                Instant.now().plusSeconds(60), null);
    }

    private AuthenticatedIdentity identity() {
        return new AuthenticatedIdentity(new IdentityPrincipal("subject-1", "alice", "Alice",
                "alice@example.test", null, Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }
}
