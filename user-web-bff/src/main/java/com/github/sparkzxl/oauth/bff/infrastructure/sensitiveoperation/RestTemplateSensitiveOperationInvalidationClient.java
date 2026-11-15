package com.github.sparkzxl.oauth.bff.infrastructure.sensitiveoperation;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * <p>
 * 通过 HTTP 调用部署本地授权服务器的敏感操作上下文作废端点。
 * </p>
 *
 * <p>只使用 BFF 配置的服务凭据认证下游，绝不转发浏览器 Cookie、CSRF 或 OAuth Token。
 * 非 2xx 响应与网络异常向调用方传播；调用方按"尽力而为"处理（不阻断登出/切租户，
 * 挑战与证据由 TTL 兜底）。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public final class RestTemplateSensitiveOperationInvalidationClient
        implements SensitiveOperationInvalidationClient {

    private final RestTemplate restTemplate;
    private final URI invalidationUri;
    private final String serviceToken;

    /**
     * 创建 HTTP 作废客户端。
     *
     * @param invalidationUri 作废端点地址
     * @param serviceToken    服务凭据（UTF-8 ≥32 字节）
     * @param connectTimeout  连接超时
     * @param readTimeout     读取超时
     * @throws IllegalArgumentException 配置缺失或凭据过短时抛出
     */
    public RestTemplateSensitiveOperationInvalidationClient(URI invalidationUri,
                                                            String serviceToken,
                                                            java.time.Duration connectTimeout,
                                                            java.time.Duration readTimeout) {
        if (invalidationUri == null || serviceToken == null || serviceToken.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "BFF sensitive operation invalidation configuration is incomplete");
        }
        if (serviceToken.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException(
                    "BFF sensitive operation invalidation service token must contain at least 32 bytes");
        }
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout((int) connectTimeout.toMillis());
        requestFactory.setReadTimeout((int) readTimeout.toMillis());
        this.restTemplate = new RestTemplate(requestFactory);
        this.invalidationUri = invalidationUri;
        this.serviceToken = serviceToken;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void invalidateForSubject(String subject) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.setBearerAuth(serviceToken);
        Map<String, String> body = new LinkedHashMap<>();
        body.put("subject", subject);
        ResponseEntity<Void> response = restTemplate.exchange(invalidationUri, HttpMethod.POST,
                new HttpEntity<>(body, headers), Void.class);
        if (!response.getStatusCode().equals(HttpStatus.ACCEPTED)) {
            throw new IllegalStateException(
                    "sensitive operation invalidation endpoint did not return accepted");
        }
    }
}
