package com.github.sparkzxl.oauth.bff.infrastructure.audit;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import com.github.sparkzxl.oauth.bff.domain.policy.BffTenantSwitchDenialReason;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

/**
 * <p>
 * 通过 HTTP 向部署本地的可靠审计入口提交 BFF 租户切换事件。
 * </p>
 *
 * <p>该适配器只使用 BFF 配置的服务凭据认证下游，绝不转发浏览器 Cookie、CSRF 或
 * OAuth Token。非 2xx 响应和网络异常均向调用方传播，以阻止本地租户选择变更。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-16
 */
public final class RestTemplateBffTenantSwitchSecurityAuditIngress
        implements BffTenantSwitchSecurityAuditIngress {

    /**
     * 审计入口幂等键请求头。
     */
    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final RestTemplate restTemplate;
    private final URI ingressUri;
    private final String serviceToken;
    private final BffTenantSwitchSecurityAuditEventFactory eventFactory;

    /**
     * 创建 HTTP 审计入口客户端。
     *
     * @param restTemplate HTTP 客户端
     * @param ingressUri   可靠审计入口地址
     * @param serviceToken BFF 到审计入口的服务凭据
     * @param eventFactory 最小审计信封工厂
     * @throws IllegalArgumentException 配置缺失或服务凭据 UTF-8 字节长度小于 32 时抛出
     */
    public RestTemplateBffTenantSwitchSecurityAuditIngress(RestTemplate restTemplate, URI ingressUri,
                                                           String serviceToken,
                                                           BffTenantSwitchSecurityAuditEventFactory eventFactory) {
        if (restTemplate == null || ingressUri == null || serviceToken == null || serviceToken.trim().isEmpty()
                || eventFactory == null) {
            throw new IllegalArgumentException("BFF security audit ingress configuration is incomplete");
        }
        if (serviceToken.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException(
                    "BFF security audit ingress service token must contain at least 32 bytes");
        }
        this.restTemplate = restTemplate;
        this.ingressUri = ingressUri;
        this.serviceToken = serviceToken;
        this.eventFactory = eventFactory;
    }

    /**
     * 向可靠审计入口提交租户切换事件。
     *
     * @param session        已认证的 BFF 服务端会话
     * @param targetTenantId 已规范化的目标租户引用
     */
    @Override
    public void publish(BffSession session, String targetTenantId) {
        submit(eventFactory.create(session, targetTenantId));
    }

    /**
     * 向可靠审计入口提交租户切换拒绝事件。
     *
     * @param session        已认证的 BFF 服务端会话
     * @param targetTenantId 已规范化的目标租户引用
     * @param reason         服务端判定的稳定拒绝原因
     */
    @Override
    public void publishDenied(BffSession session, String targetTenantId, BffTenantSwitchDenialReason reason) {
        submit(eventFactory.createDenied(session, targetTenantId, reason));
    }

    private void submit(BffTenantSwitchSecurityAuditEvent event) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.setBearerAuth(serviceToken);
        headers.set(IDEMPOTENCY_KEY_HEADER, event.idempotencyKey());
        ResponseEntity<Void> response = restTemplate.exchange(ingressUri, HttpMethod.POST,
                new HttpEntity<>(event.requestBody(), headers), Void.class);
        if (HttpStatus.ACCEPTED != response.getStatusCode()) {
            throw new IllegalStateException("BFF security audit ingress did not return accepted");
        }
    }
}
