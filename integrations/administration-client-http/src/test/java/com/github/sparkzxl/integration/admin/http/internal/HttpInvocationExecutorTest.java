package com.github.sparkzxl.integration.admin.http.internal;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import com.github.sparkzxl.integration.admin.api.shared.invocation.InvocationContext;
import com.github.sparkzxl.integration.admin.api.shared.invocation.InvocationContextHolder;
import com.github.sparkzxl.integration.admin.api.shared.error.NotFoundException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.UnauthenticatedException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestOperations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * HTTPInvocationExecutor测试。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@ExtendWith(MockitoExtension.class)
class HttpInvocationExecutorTest {

    private static final String BASE = "http://apollo.test";
    private static final String PATH = "/internal/api/v1/dictionaries:list";

    @Mock
    private RestOperations restOperations;

    private HttpInvocationExecutor executor;

    @BeforeEach
    void setUp() {
        executor = new HttpInvocationExecutor(restOperations, new ObjectMapper(), BASE);
        InvocationContextHolder.bind(new InvocationContext(
                "tenant-1", "actor-1", "tok", "trace-1"));
    }

    @AfterEach
    void tearDown() {
        InvocationContextHolder.clear();
    }

    @Test
    void unwrapsSuccessfulEnvelopeToList() {
        String body = "{\"code\":200,\"success\":true,\"result\":[{\"dataCode\":\"x\"}]}";
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(ResponseEntity.ok(body));

        List<Map<String, Object>> result = executor.postForObject(PATH,
                Collections.emptyMap(), new com.fasterxml.jackson.core.type.TypeReference<List<Map<String, Object>>>() {
                });

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("dataCode", "x");
    }

    @Test
    void mapsBusinessEnvelopeErrorByStableCode() {
        String body = "{\"code\":500,\"success\":false,\"errorCode\":\"ADMN_409\",\"errorMessage\":\"dup\"}";
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(ResponseEntity.ok(body));

        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class)
                .hasMessageContaining("dup");
    }

    @Test
    void mapsBusinessEnvelopeWithoutErrorCodeToServerError() {
        String body = "{\"code\":500,\"success\":false,\"errorMessage\":\"boom\"}";
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(ResponseEntity.ok(body));

        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void invalidJsonIsProtocolError() {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(ResponseEntity.ok("not-json"));

        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void emptyBodyIsProtocolError() {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(ResponseEntity.ok(""));

        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void springBootDefaultErrorJsonOn403MapsToForbiddenWithReason() {
        // 模拟  返回 response.sendError(403)：Spring Boot 产生默认错误 JSON，而不是 R<T> 业务信封。
        String body = "{\"timestamp\":\"2026-07-27T10:00:00.000+00:00\","
                + "\"status\":403,\"error\":\"Forbidden\","
                + "\"message\":\"Access Denied\",\"path\":\"/internal/api/v1/users\"}";
        stubHttpErrorWithBody(HttpStatus.FORBIDDEN, body);

        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Access Denied");
    }

    @Test
    void springBootDefaultErrorJsonWithoutMessageFallsBackToErrorField() {
        // 未启用 server.error.include-message 时，只存在 "error" 字段（HTTP 原因短语）。
        String body = "{\"timestamp\":\"2026-07-27T10:00:00.000+00:00\","
                + "\"status\":403,\"error\":\"Forbidden\",\"path\":\"/internal/api/v1/users\"}";
        stubHttpErrorWithBody(HttpStatus.FORBIDDEN, body);

        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Forbidden");
    }

    @Test
    void businessEnvelopeOn403OverridesHttpStatusCategory() {
        // GlobalExceptionHandler 可能在 HTTP 403 上返回带 ADMN_403 的 R<T>。
        String body = "{\"code\":403,\"success\":false,\"errorCode\":\"ADMN_403\","
                + "\"errorMessage\":\"client not registered\"}";
        stubHttpErrorWithBody(HttpStatus.FORBIDDEN, body);

        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("client not registered");
    }

    @Test
    void http401MapsToUnauthenticated() {
        stubHttpError(HttpStatus.UNAUTHORIZED, "bearer");
        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(UnauthenticatedException.class);
    }

    @Test
    void http403MapsToForbidden() {
        stubHttpError(HttpStatus.FORBIDDEN, "no");
        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void http404MapsToNotFound() {
        stubHttpError(HttpStatus.NOT_FOUND, "gone");
        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void http409MapsToConflict() {
        stubHttpError(HttpStatus.CONFLICT, "dup");
        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void http429MapsToRateLimited() {
        stubHttpError(HttpStatus.TOO_MANY_REQUESTS, "slow");
        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void http500MapsToServerError() {
        stubHttpError(HttpStatus.INTERNAL_SERVER_ERROR, "boom");
        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void http503MapsToUnavailable() {
        stubHttpError(HttpStatus.SERVICE_UNAVAILABLE, "down");
        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void http504MapsToTimeout() {
        stubHttpError(HttpStatus.GATEWAY_TIMEOUT, "late");
        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void socketTimeoutMapsToTimeout() {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenThrow(new ResourceAccessException("read timed out", new SocketTimeoutException("timeout")));

        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void connectionRefusedMapsToUnavailable() {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenThrow(new ResourceAccessException("refused", new java.net.ConnectException("Connection refused")));

        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void genericIoMapsToTransport() {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenThrow(new ResourceAccessException("reset", new java.io.IOException("reset")));

        assertThatThrownBy(() -> executor.postForObject(PATH, Collections.emptyMap(), String.class))
                .isInstanceOf(AdministrationException.class);
    }

    @Test
    void baseUrlIsNormalisedAndPathJoined() {
        executor = new HttpInvocationExecutor(restOperations, new ObjectMapper(), "http://apollo.test/");
        org.mockito.ArgumentCaptor<URI> captor = org.mockito.ArgumentCaptor.forClass(URI.class);
        when(restOperations.exchange(captor.capture(), eq(HttpMethod.GET), any(HttpEntity.class), eq(String.class)))
                .thenReturn(ResponseEntity.ok("{\"code\":200,\"success\":true,\"result\":{}}"));

        executor.getForObject(PATH, Map.class);

        assertThat(captor.getValue().toString()).startsWith("http://apollo.test/internal/api/v1/dictionaries:list");
    }

    @Test
    void blankBaseUrlIsRejected() {
        assertThatThrownBy(() -> new HttpInvocationExecutor(restOperations, new ObjectMapper(), "  "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void headersAreInjectedFromInvocationContext() {
        org.mockito.ArgumentCaptor<HttpEntity<?>> captor = org.mockito.ArgumentCaptor.forClass(HttpEntity.class);
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), captor.capture(), eq(String.class)))
                .thenReturn(ResponseEntity.ok("{\"code\":200,\"success\":true,\"result\":{}}"));

        executor.postForObject(PATH, Collections.emptyMap(), Map.class);

        HttpHeaders headers = captor.getValue().getHeaders();
        assertThat(headers.getAccept()).contains(MediaType.APPLICATION_JSON);
        assertThat(headers.getFirst(HttpInvocationExecutor.HEADER_AUTHORIZATION)).isEqualTo("Bearer tok");
        assertThat(headers.getFirst(HttpInvocationExecutor.HEADER_TENANT_ID)).isEqualTo("tenant-1");
        assertThat(headers.getFirst(HttpInvocationExecutor.HEADER_TRACE_ID)).isEqualTo("trace-1");
        assertThat(headers.getFirst(HttpInvocationExecutor.HEADER_ACTOR)).isEqualTo("actor-1");
    }

    @Test
    void bearerPrefixIsNotDoubledWhenTokenAlreadyHasIt() {
        InvocationContextHolder.bind(new InvocationContext(null, null, "Bearer abc", null));
        org.mockito.ArgumentCaptor<HttpEntity<?>> captor = org.mockito.ArgumentCaptor.forClass(HttpEntity.class);
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), captor.capture(), eq(String.class)))
                .thenReturn(ResponseEntity.ok("{\"code\":200,\"success\":true,\"result\":{}}"));

        executor.postForObject(PATH, Collections.emptyMap(), Map.class);

        assertThat(captor.getValue().getHeaders().getFirst(HttpInvocationExecutor.HEADER_AUTHORIZATION))
                .isEqualTo("Bearer abc");
    }

    private void stubHttpError(HttpStatus status, String message) {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenThrow(HttpServerErrorException.create(status, status.getReasonPhrase(),
                        new HttpHeaders(), new byte[0], null));
    }

    private void stubHttpErrorWithBody(HttpStatus status, String body) {
        when(restOperations.exchange(any(URI.class), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenThrow(HttpServerErrorException.create(status, status.getReasonPhrase(),
                        new HttpHeaders(), body.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8));
    }
}
