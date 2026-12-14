package com.github.sparkzxl.oauth.bff.infrastructure.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.*;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.bff.infrastructure.context.BffCorrelationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import com.github.sparkzxl.oauth.sharedkernel.security.ManagementTenantAccessPolicy;
import com.github.sparkzxl.oauth.sharedkernel.security.SelfServiceTenantPolicy;
import com.github.sparkzxl.oauth.sharedkernel.security.TenantContextSignature;
import com.github.sparkzxl.security.keyring.api.BffTenantContextSigner;
import org.springframework.http.*;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResponseExtractor;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Rest模板BFF管理Api客户端。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@Slf4j
public final class RestTemplateBffAdminApiClient implements BffAdminApiClient {

    private static final Pattern SAFE_CORRELATION_ID = Pattern.compile("[A-Za-z0-9._-]{1,128}");
    private static final Set<String> FORWARDED_REQUEST_HEADERS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            HttpHeaders.ACCEPT, HttpHeaders.ACCEPT_LANGUAGE, HttpHeaders.CONTENT_TYPE,
            HttpHeaders.IF_MATCH, HttpHeaders.IF_NONE_MATCH, HttpHeaders.IF_MODIFIED_SINCE,
            HttpHeaders.RANGE,
            // 租户聚合初始化的幂等键只由 HTTP 边界注入（DTO @JsonIgnore），必须透传到管理面
            "Idempotency-Key")));
    private static final Set<String> BLOCKED_RESPONSE_HEADERS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            HttpHeaders.CONNECTION, "Keep-Alive", HttpHeaders.PROXY_AUTHENTICATE,
            HttpHeaders.PROXY_AUTHORIZATION, "TE", HttpHeaders.TRAILER,
            HttpHeaders.TRANSFER_ENCODING, HttpHeaders.UPGRADE, HttpHeaders.CONTENT_LENGTH,
            HttpHeaders.SET_COOKIE, HttpHeaders.SET_COOKIE2, BffCorrelationFilter.HEADER_NAME)));

    private final RestTemplate restTemplate;
    private final RestTemplate streamingRestTemplate;
    private final URI adminApiBaseUri;
    private final BffTenantContextSigner tenantContextSigner;
    private final ObjectMapper objectMapper;

    /**
     * RestTemplateBffAdminApiClient构造器。
     *
     * @param restTemplate          rest模板参数
     * @param streamingRestTemplate 流式rest模板参数（关闭请求体缓冲）
     * @param adminApiBaseUri       管理Api基础URI参数
     * @param tenantContextSigner   租户上下文Signer参数
     * @param objectMapper          objectMapper参数
     */
    public RestTemplateBffAdminApiClient(RestTemplate restTemplate,
                                         RestTemplate streamingRestTemplate,
                                         URI adminApiBaseUri,
                                         BffTenantContextSigner tenantContextSigner,
                                         ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.streamingRestTemplate = streamingRestTemplate;
        this.adminApiBaseUri = adminApiBaseUri;
        this.tenantContextSigner = tenantContextSigner;
        this.objectMapper = objectMapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ResponseEntity<?> forward(HttpMethod method,
                                     String adminPath,
                                     String rawQuery,
                                     HttpHeaders requestHeaders,
                                     byte[] body,
                                     BffSession session) {
        HttpHeaders headers = outboundHeaders(requestHeaders, session, adminPath);
        HttpEntity<byte[]> request = new HttpEntity<>(body, headers);
        try {
            // 使用原始字节，避免把固定的管理代理耦合到下游 content-type 转换器。
            ResponseEntity<byte[]> response = restTemplate.exchange(targetUri(adminPath, rawQuery), method, request,
                    byte[].class);
            return response(response.getBody(), response.getHeaders(), response.getStatusCode());
        } catch (RestClientResponseException exception) {
            log.warn("BFF admin API downstream error | method={} path={} downstreamStatus={} responseBytes={}",
                    method, adminPath, exception.getRawStatusCode(),
                    exception.getResponseBodyAsByteArray().length);
            return response(exception.getResponseBodyAsByteArray(), exception.getResponseHeaders(),
                    HttpStatus.valueOf(exception.getRawStatusCode()));
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>请求体经关闭缓冲的流式工厂直传下游；响应仍按小型字节缓冲处理。
     * 下游错误透传状态码与响应体，与 {@link #forward} 契约一致。</p>
     */
    @Override
    public ResponseEntity<?> forwardStreaming(HttpMethod method,
                                              String adminPath,
                                              String rawQuery,
                                              HttpHeaders requestHeaders,
                                              InputStream body,
                                              long contentLength,
                                              BffSession session) {
        HttpHeaders headers = outboundHeaders(requestHeaders, session, adminPath);
        // chunked 上游（长度 -1）不设长度，由出站客户端按 chunked 转发，与接片接口声明校验对齐。
        if (contentLength >= 0) {
            headers.setContentLength(contentLength);
        }
        try {
            return streamingRestTemplate.execute(
                    targetUri(adminPath, rawQuery),
                    method,
                    request -> {
                        request.getHeaders().addAll(headers);
                        StreamUtils.copy(body, request.getBody());
                    },
                    streamingResponseExtractor());
        } catch (RestClientResponseException exception) {
            log.warn("BFF admin API streaming downstream error | method={} path={} downstreamStatus={}",
                    method, adminPath, exception.getRawStatusCode());
            return response(exception.getResponseBodyAsByteArray(), exception.getResponseHeaders(),
                    HttpStatus.valueOf(exception.getRawStatusCode()));
        }
    }

    /**
     * 构造流式转发的响应提取器：响应体按小型字节缓冲处理，状态与响应头原样透传。
     *
     * @return 响应提取器
     */
    private ResponseExtractor<ResponseEntity<?>> streamingResponseExtractor() {
        return clientResponse -> {
            HttpHeaders source = clientResponse.getHeaders();
            byte[] responseBody = StreamUtils.copyToByteArray(clientResponse.getBody());
            return response(responseBody, source, HttpStatus.valueOf(clientResponse.getStatusCode().value()));
        };
    }

    private ResponseEntity<?> response(byte[] body, HttpHeaders source, HttpStatus status) {
        HttpHeaders headers = responseHeaders(source);
        if (body == null || body.length == 0) {
            return new ResponseEntity<>(null, headers, status);
        }
        MediaType contentType = headers.getContentType();
        if (isJson(contentType)) {
            try {
                JsonNode jsonBody = objectMapper.readTree(body);
                return new ResponseEntity<>(jsonBody, headers, status);
            } catch (IOException exception) {
                throw new IllegalStateException("Unable to parse BFF admin API JSON response", exception);
            }
        }
        if (contentType == null) {
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        }
        return new ResponseEntity<>(body, headers, status);
    }

    private boolean isJson(MediaType contentType) {
        return contentType != null
                && (contentType.isCompatibleWith(MediaType.APPLICATION_JSON)
                || "json".equalsIgnoreCase(contentType.getSubtype())
                || contentType.getSubtype().endsWith("+json"));
    }

    private HttpHeaders responseHeaders(HttpHeaders source) {
        HttpHeaders result = new HttpHeaders();
        if (source != null) {
            for (java.util.Map.Entry<String, java.util.List<String>> entry : source.entrySet()) {
                if (shouldForwardResponseHeader(entry.getKey(), source)) {
                    result.put(entry.getKey(), entry.getValue());
                }
            }
        }
        return result;
    }

    private boolean shouldForwardResponseHeader(String name, HttpHeaders source) {
        if (containsIgnoreCase(BLOCKED_RESPONSE_HEADERS, name)) {
            return false;
        }
        for (String connectionHeader : source.getConnection()) {
            if (name.equalsIgnoreCase(connectionHeader)) {
                return false;
            }
        }
        return true;
    }

    private boolean containsIgnoreCase(Set<String> values, String candidate) {
        for (String value : values) {
            if (value.equalsIgnoreCase(candidate)) {
                return true;
            }
        }
        return false;
    }

    private URI targetUri(String adminPath, String rawQuery) {
        return UriComponentsBuilder.fromUri(adminApiBaseUri).path(adminPath).replaceQuery(rawQuery).build(true).toUri();
    }

    private HttpHeaders outboundHeaders(HttpHeaders source, BffSession session, String adminPath) {
        HttpHeaders result = new HttpHeaders();
        for (String header : FORWARDED_REQUEST_HEADERS) {
            List<String> values = source.get(header);
            if (values != null) {
                result.put(header, values);
            }
        }
        String correlationId = safeCorrelationId(source);
        if (correlationId != null) {
            result.set(BffCorrelationFilter.HEADER_NAME, correlationId);
        }
        if (StringUtils.isBlank(session.accessToken())) {
            log.error("BFF admin API forwarding failed: session has no access token | registrationId={} subject={}",
                    session.registrationId(), session.identity().principal().subject());
            throw new IllegalArgumentException("BFF session does not contain an access token");
        }
        result.set(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken());
        if (!SelfServiceTenantPolicy.usesIdentityTenant(adminPath)
                && OauthConstant.APP_ID_MASTER.equals(session.registrationId())
                && StringUtils.isNotBlank(session.selectedTenantId())) {
            // A-09（2026-11-05）：签工作租户头前先做主体准入判定——只有 master 租户的
            // master 用户才允许代表非本人租户（工作租户委托）；其余主体一律不签头，
            // 下游 admin 边界回落身份租户（与 change-tenant 的 403 同源判定）。
            AuthenticatedIdentity identity = session.identity();
            ManagementTenantAccessPolicy.DenialReason denialReason = ManagementTenantAccessPolicy.denialReason(
                    session.registrationId(),
                    identity == null || identity.principal() == null ? null : identity.principal().tenantId(),
                    identity == null || identity.claims() == null ? null : identity.claims().get("userType"));
            if (denialReason != null) {
                log.warn("BFF admin API skipped work-tenant signing: actor is not a master user "
                        + "| registrationId={} reason={}", session.registrationId(), denialReason);
                return result;
            }
            String timestamp = String.valueOf(System.currentTimeMillis());
            result.set("tenantId", session.selectedTenantId());
            result.set(TenantContextSignature.SOURCE_HEADER,
                    TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE);
            result.set(TenantContextSignature.TIMESTAMP_HEADER, timestamp);
            result.set(TenantContextSignature.SIGNATURE_HEADER, tenantContextSigner.sign(
                    TenantContextSignature.APOLLO_USER_WEB_ADMIN_SOURCE,
                    session.selectedTenantId(), timestamp, session.accessToken()));
        }
        return result;
    }

    private String safeCorrelationId(HttpHeaders source) {
        List<String> values = source.get(BffCorrelationFilter.HEADER_NAME);
        if (values == null || values.size() != 1) {
            return null;
        }
        String value = values.get(0);
        return value != null && SAFE_CORRELATION_ID.matcher(value).matches() ? value : null;
    }
}
