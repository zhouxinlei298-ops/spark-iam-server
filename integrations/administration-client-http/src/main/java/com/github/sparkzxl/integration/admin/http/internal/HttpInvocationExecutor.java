package com.github.sparkzxl.integration.admin.http.internal;

import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationErrorCode;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import com.github.sparkzxl.integration.admin.api.shared.error.NotFoundException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.UnauthenticatedException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.invocation.InvocationContext;
import com.github.sparkzxl.integration.admin.api.shared.invocation.InvocationContextHolder;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.util.Map;

import org.springframework.http.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestOperations;

/**
 * HTTP 调用执行器。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpInvocationExecutor {

    /**
     * 授权
     */
    static final String HEADER_AUTHORIZATION = "Authorization";
    static final String HEADER_TENANT_ID = "tenantId";
    static final String HEADER_TRACE_ID = "trace_id";
    static final String HEADER_ACTOR = "X-Apollo-Actor";
    static final String BEARER_PREFIX = "Bearer ";

    private final RestOperations restOperations;
    private final ObjectMapper objectMapper;
    private final String baseUrl;

    /**
     * HttpInvocationExecutor构造器。
     *
     * @param restOperations restOperations参数
     * @param objectMapper   objectMapper参数
     * @param baseUrl        基础URL参数
     */
    public HttpInvocationExecutor(RestOperations restOperations, ObjectMapper objectMapper, String baseUrl) {
        this.restOperations = restOperations;
        this.objectMapper = objectMapper;
        this.baseUrl = normaliseBaseUrl(baseUrl);
    }

    /**
     * 获取Object。
     *
     * @param path         path参数
     * @param responseType 响应类型参数
     * @return 处理结果
     */
    public <T> T getForObject(String path, Class<T> responseType) {
        return getForObject(path, responseType, null);
    }

    /**
     * 获取Object。
     *
     * @param path         path参数
     * @param responseType 响应类型参数
     * @param queryParams  查询参数参数
     * @return 处理结果
     */
    public <T> T getForObject(String path, Class<T> responseType, Map<String, ?> queryParams) {
        return exchange(HttpMethod.GET, path, queryParams, null, responseType);
    }

    /**
     * 获取Object。
     *
     * @param path         path参数
     * @param responseType 响应类型参数
     * @return 处理结果
     */
    public <T> T getForObject(String path, TypeReference<T> responseType) {
        return getForObject(path, responseType, null);
    }

    /**
     * 获取Object。
     *
     * @param path         path参数
     * @param responseType 响应类型参数
     * @param queryParams  查询参数参数
     * @return 处理结果
     */
    public <T> T getForObject(String path, TypeReference<T> responseType, Map<String, ?> queryParams) {
        return exchange(HttpMethod.GET, path, queryParams, null, responseType);
    }

    /**
     * 发送 POST 请求并解析响应。
     *
     * @param path         请求路径
     * @param body         请求体
     * @param responseType 响应类型
     * @return 处理结果
     */
    public <T> T postForObject(String path, Object body, Class<T> responseType) {
        return exchange(HttpMethod.POST, path, null, body, responseType);
    }

    /**
     * 发送 POST 请求并解析响应。
     *
     * @param path         请求路径
     * @param body         请求体
     * @param responseType 响应类型
     * @return 处理结果
     */
    public <T> T postForObject(String path, Object body, TypeReference<T> responseType) {
        return exchange(HttpMethod.POST, path, null, body, responseType);
    }

    /**
     * 删除Object。
     *
     * @param path         path参数
     * @param responseType 响应类型参数
     * @param queryParams  查询参数参数
     * @return 处理结果
     */
    public <T> T deleteForObject(String path, Class<T> responseType, Map<String, ?> queryParams) {
        return exchange(HttpMethod.DELETE, path, queryParams, null, responseType);
    }

    private <T> T exchange(HttpMethod method, String path, Map<String, ?> queryParams,
                           Object body, Class<T> responseType) {
        return doExchange(method, path, queryParams, body, responseType, null);
    }

    private <T> T exchange(HttpMethod method, String path, Map<String, ?> queryParams,
                           Object body, TypeReference<T> responseType) {
        return doExchange(method, path, queryParams, body, null, responseType);
    }

    @SuppressWarnings("unchecked")
    private <T> T doExchange(HttpMethod method, String path, Map<String, ?> queryParams,
                             Object body, Class<T> classResponse, TypeReference<T> typeResponse) {
        URI uri = buildUri(path, queryParams);
        HttpHeaders headers = buildHeaders();
        HttpEntity<Object> entity = new HttpEntity<>(body, headers);
        String raw;
        try {
            ResponseEntity<String> response = restOperations.exchange(uri, method, entity, String.class);
            raw = response.getBody();
        } catch (ResourceAccessException e) {
            // 客户端侧的 I/O、连接拒绝、DNS、读写超时
            throw mapTransportException(uri, e);
        } catch (HttpClientErrorException | HttpServerErrorException e) {
            throw mapHttpStatusException(uri, e);
        }
        return unwrap(raw, classResponse, typeResponse, uri);
    }

    private URI buildUri(String path, Map<String, ?> queryParams) {
        StringBuilder sb = new StringBuilder(baseUrl);
        if (!path.startsWith("/")) {
            sb.append('/');
        }
        sb.append(path);
        if (queryParams != null && !queryParams.isEmpty()) {
            char sep = sb.indexOf("?") >= 0 ? '&' : '?';
            for (Map.Entry<String, ?> entry : queryParams.entrySet()) {
                if (entry.getValue() == null) {
                    continue;
                }
                sb.append(sep).append(entry.getKey()).append('=')
                        .append(encode(String.valueOf(entry.getValue())));
                sep = '&';
            }
        }
        return URI.create(sb.toString());
    }

    private static String encode(String value) {
        // 对常见查询值集做最小化 ASCII 安全编码；复杂值通过 JSON 请求体发送，因此查询参数保持简单（ID、编码、类型）。
        return value.replace("%", "%25")
                .replace(" ", "%20")
                .replace("&", "%26")
                .replace("+", "%2B")
                .replace("#", "%23");
    }

    private HttpHeaders buildHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(java.util.Collections.singletonList(MediaType.APPLICATION_JSON));
        InvocationContext ctx = InvocationContextHolder.get();
        if (ctx == null) {
            ctx = InvocationContext.empty();
        }
        if (ctx.getBearerToken() != null && !ctx.getBearerToken().isEmpty()) {
            String token = ctx.getBearerToken();
            if (!token.startsWith(BEARER_PREFIX)) {
                token = BEARER_PREFIX + token;
            }
            headers.set(HEADER_AUTHORIZATION, token);
        }
        if (ctx.getTenantId() != null && !ctx.getTenantId().isEmpty()) {
            headers.set(HEADER_TENANT_ID, ctx.getTenantId());
        }
        if (ctx.getTraceId() != null && !ctx.getTraceId().isEmpty()) {
            headers.set(HEADER_TRACE_ID, ctx.getTraceId());
        }
        if (ctx.getActor() != null && !ctx.getActor().isEmpty()) {
            headers.set(HEADER_ACTOR, ctx.getActor());
        }
        return headers;
    }

    private <T> T unwrap(String raw, Class<T> classResponse, TypeReference<T> typeResponse, URI uri) {
        if (raw == null || raw.isEmpty()) {
            throw new AdministrationException(AdministrationErrorCode.PROTOCOL, "Empty response body from " + uri);
        }
        ResponseEnvelope envelope;
        try {
            envelope = objectMapper.readValue(raw, ResponseEnvelope.class);
        } catch (IOException e) {
            throw new AdministrationException(AdministrationErrorCode.PROTOCOL, "Cannot parse response from " + uri + ": " + e.getMessage(), e);
        }
        if (envelope.success || envelope.code == 200) {
            Object result = envelope.result;
            if (result == null && classResponse == Void.class) {
                return null;
            }
            try {
                if (typeResponse != null) {
                    return objectMapper.convertValue(result, typeResponse);
                }
                if (classResponse != null) {
                    if (result == null) {
                        return null;
                    }
                    return objectMapper.convertValue(result, classResponse);
                }
            } catch (IllegalArgumentException e) {
                throw new AdministrationException(AdministrationErrorCode.PROTOCOL, "Cannot map response payload from " + uri + ": " + e.getMessage(), e);
            }
            throw new AdministrationException(AdministrationErrorCode.PROTOCOL, "No response type specified for " + uri);
        }
        // 信封中携带的业务失败。若是本系统错误码则按编码映射，否则回退到默认服务端错误分类。
        throw mapBusinessException(uri, envelope);
    }

    private AdministrationException mapBusinessException(URI uri, ResponseEnvelope envelope) {
        String code = envelope.errorCode;
        String reason = envelope.errorMessage != null ? envelope.errorMessage : envelope.message;
        if (reason == null || reason.isEmpty()) {
            reason = "Business failure from " + uri;
        }
        AdministrationErrorCode matched = matchCode(code);
        // 错误码不属于本系统的业务失败仍视为服务端故障；向上传递服务端提供的消息，但回退到通用分类，确保客户端始终获得有类型的异常。
        return toException(matched != null ? matched : AdministrationErrorCode.SERVER_ERROR, reason, null);
    }

    private AdministrationException mapHttpStatusException(URI uri, RuntimeException ex) {
        int status;
        String body;
        if (ex instanceof HttpClientErrorException) {
            status = ((HttpClientErrorException) ex).getRawStatusCode();
            body = ((HttpClientErrorException) ex).getResponseBodyAsString();
        } else if (ex instanceof HttpServerErrorException) {
            status = ((HttpServerErrorException) ex).getRawStatusCode();
            body = ((HttpServerErrorException) ex).getResponseBodyAsString();
        } else {
            status = 500;
            body = null;
        }
        AdministrationErrorCode category = AdministrationErrorCode.fromHttpStatus(status);
        // 如果信封中提供了服务端业务编码/消息，优先使用。
        ResponseEnvelope envelope = tryParseEnvelope(body);
        String reason;
        if (envelope != null) {
            reason = resolveEnvelopeReason(envelope, ex);
            if (envelope.errorCode != null) {
                AdministrationErrorCode matched = matchCode(envelope.errorCode);
                if (matched != null) {
                    category = matched;
                }
            }
        } else {
            // 不是业务信封——可能是 Spring Boot 默认错误 JSON（来自拦截器/过滤器中的 response.sendError）或空响应体。
            reason = resolveRawErrorReason(body, ex);
        }
        return toException(category, reason, ex);
    }

    /**
     * 解析Envelope原因。
     *
     * @param envelope envelope参数
     * @param ex       ex参数
     * @return 字符串结果
     */
    private String resolveEnvelopeReason(ResponseEnvelope envelope, RuntimeException ex) {
        if (envelope.errorMessage != null && !envelope.errorMessage.isEmpty()) {
            return envelope.errorMessage;
        }
        if (envelope.message != null && !envelope.message.isEmpty()) {
            return envelope.message;
        }
        return ex.getMessage();
    }

    /**
     * 解析Raw错误原因。
     *
     * @param body body参数
     * @param ex   ex参数
     * @return 字符串结果
     */
    @SuppressWarnings("unchecked")
    private String resolveRawErrorReason(String body, RuntimeException ex) {
        if (body == null || body.isEmpty()) {
            return ex.getMessage();
        }
        try {
            Map<String, Object> map = objectMapper.readValue(body, Map.class);
            Object message = map.get("message");
            if (message != null && !String.valueOf(message).isEmpty()) {
                return String.valueOf(message);
            }
            Object error = map.get("error");
            if (error != null && !String.valueOf(error).isEmpty()) {
                return String.valueOf(error);
            }
        } catch (IOException ignored) {
            // 不是 JSON——回退到异常消息
        }
        return ex.getMessage();
    }

    private AdministrationException mapTransportException(URI uri, ResourceAccessException ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        String name = cause.getClass().getSimpleName();
        if (name.contains("Timeout") || name.contains("SocketTimeout")) {
            return new AdministrationException(AdministrationErrorCode.TIMEOUT, "Read/connect timeout calling " + uri + ": " + cause.getMessage(), ex);
        }
        // 缺少提供方/连接被拒绝应视为不可用，而不是硬传输故障，与 Dubbo 的“无提供方”映射保持一致。
        if (name.contains("Connect") || name.contains("UnknownHost")
                || name.contains("NoRoute") || name.contains("Refused")) {
            return new AdministrationException(AdministrationErrorCode.UNAVAILABLE, "Cannot reach " + uri + ": " + cause.getMessage(), ex);
        }
        return new AdministrationException(AdministrationErrorCode.TRANSPORT, "Transport failure calling " + uri + ": " + cause.getMessage(), ex);
    }

    private AdministrationException toException(AdministrationErrorCode category, String reason, Throwable cause) {
        switch (category) {
            case UNAUTHENTICATED:
                return cause != null ? new UnauthenticatedException(reason, cause) : new UnauthenticatedException(reason);
            case FORBIDDEN:
                return cause != null ? new ForbiddenException(reason, cause) : new ForbiddenException(reason);
            case NOT_FOUND:
                return cause != null ? new NotFoundException(reason, cause) : new NotFoundException(reason);
            case CONFLICT:
                return cause != null ? new AdministrationException(AdministrationErrorCode.CONFLICT, reason, cause) : new AdministrationException(AdministrationErrorCode.CONFLICT, reason);
            case RATE_LIMITED:
                return cause != null ? new AdministrationException(AdministrationErrorCode.RATE_LIMITED, reason, cause) : new AdministrationException(AdministrationErrorCode.RATE_LIMITED, reason);
            case TIMEOUT:
                return cause != null ? new AdministrationException(AdministrationErrorCode.TIMEOUT, reason, cause) : new AdministrationException(AdministrationErrorCode.TIMEOUT, reason);
            case UNAVAILABLE:
                return cause != null ? new AdministrationException(AdministrationErrorCode.UNAVAILABLE, reason, cause) : new AdministrationException(AdministrationErrorCode.UNAVAILABLE, reason);
            case TRANSPORT:
                return cause != null ? new AdministrationException(AdministrationErrorCode.TRANSPORT, reason, cause) : new AdministrationException(AdministrationErrorCode.TRANSPORT, reason);
            case PROTOCOL:
                return cause != null ? new AdministrationException(AdministrationErrorCode.PROTOCOL, reason, cause) : new AdministrationException(AdministrationErrorCode.PROTOCOL, reason);
            case SERVER_ERROR:
            case CLIENT:
            default:
                return cause != null ? new AdministrationException(AdministrationErrorCode.SERVER_ERROR, reason, cause) : new AdministrationException(AdministrationErrorCode.SERVER_ERROR, reason);
        }
    }

    /**
     * match编码。
     *
     * @param code 编码参数
     * @return 处理结果
     */
    private AdministrationErrorCode matchCode(String code) {
        if (code == null || code.isEmpty()) {
            return null;
        }
        for (AdministrationErrorCode candidate : AdministrationErrorCode.values()) {
            if (candidate.code().equals(code)) {
                return candidate;
            }
        }
        return null;
    }

    private ResponseEnvelope tryParseEnvelope(String body) {
        if (body == null || body.isEmpty()) {
            return null;
        }
        try {
            // 仅当响应体携带 R<T> 标记字段 'success' 时才按业务信封处理。response.sendError() 产生的 Spring Boot 默认错误 JSON 为 {timestamp, status, error,
            // path}，否则会被解析为字段全空的 ResponseEnvelope，造成误导。
            if (!objectMapper.readTree(body).has("success")) {
                return null;
            }
            return objectMapper.readValue(body, ResponseEnvelope.class);
        } catch (IOException e) {
            return null;
        }
    }

    private static String normaliseBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("administration HTTP base URL must not be blank");
        }
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

}
