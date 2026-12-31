package com.github.sparkzxl.oauth.bff.application.service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import com.github.sparkzxl.oauth.bff.domain.policy.BffConsolePathPolicy;
import com.github.sparkzxl.oauth.bff.infrastructure.api.BffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.util.UriUtils;

/**
 * 管理ApiProxy应用服务。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
public class AdminApiProxyApplicationService {

    private static final String BFF_ADMIN_PREFIX = "/bff";

    private final BffAdminApiClient adminApiClient;

    /**
     * AdminApiProxyApplicationService构造器。
     *
     * @param adminApiClient 管理接口 HTTP 客户端
     */
    public AdminApiProxyApplicationService(BffAdminApiClient adminApiClient) {
        this.adminApiClient = adminApiClient;
    }

    /**
     * 上下文租户。
     *
     * @param session  当前会话
     * @param tenantId 要查询的租户标识
     * @return 下游返回的租户信息，状态码与响应头原样透传
     */
    public ResponseEntity<?> contextTenant(BffSession session, String tenantId) {
        String query = "tenantId=" + UriUtils.encodeQueryParam(tenantId, StandardCharsets.UTF_8);
        // 与 /me/info（会话资料增强）同理：内部调用没有浏览器转发的 Accept，客户端会按 byte[] 响应类型推导出
        // application/octet-stream, application/cbor, ... 的顺序，被类路径里的 CBOR 转换器抢走内容协商。
        HttpHeaders requestHeaders = new HttpHeaders();
        requestHeaders.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        ResponseEntity<?> downstream = adminApiClient.forward(HttpMethod.GET,
                "/admin/tenant/getByTenantId", query, requestHeaders, new byte[0], session);
        if (downstream.getBody() == null) {
            return ResponseEntity.status(downstream.getStatusCode()).cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.status(downstream.getStatusCode()).headers(downstream.getHeaders())
                .cacheControl(CacheControl.noStore()).body(downstream.getBody());
    }

    /**
     * 转发。
     *
     * @param session     当前会话，用于附带持有者令牌
     * @param requestUri  浏览器发起的原始请求路径
     * @param contextPath 应用上下文路径
     * @param method      请求方法
     * @param query       查询串，可为空
     * @param headers     请求头
     * @param body        请求体，无请求体时为空
     * @return 下游响应，状态码与响应头原样透传
     */
    public ResponseEntity<?> forward(BffSession session, String requestUri, String contextPath,
                                     HttpMethod method, String query, HttpHeaders headers, byte[] body) {
        ResponseEntity<?> downstreamResponse = adminApiClient.forward(method, adminPath(requestUri, contextPath),
                query, headers, body == null ? new byte[0] : body, session);
        if (HttpMethod.HEAD == method && downstreamResponse.getBody() != null) {
            return new ResponseEntity<>(null, downstreamResponse.getHeaders(), downstreamResponse.getStatusCode());
        }
        return downstreamResponse;
    }

    /**
     * 流式转发：请求体不经全量缓冲直传下游，供服务端接片等大请求使用。
     *
     * @param session       当前会话，用于附带持有者令牌
     * @param requestUri    浏览器发起的原始请求路径
     * @param contextPath   应用上下文路径
     * @param method        HTTP方法
     * @param query         查询串，可为空
     * @param headers       请求头
     * @param body          请求体流；由调用方关闭
     * @param contentLength 请求体声明长度
     * @return 下游响应
     */
    public ResponseEntity<?> forwardStreaming(BffSession session, String requestUri, String contextPath,
                                              HttpMethod method, String query, HttpHeaders headers,
                                              InputStream body, long contentLength) {
        return adminApiClient.forwardStreaming(method, adminPath(requestUri, contextPath),
                query, headers, body, contentLength, session);
    }

    /**
     * 转发自服务代理（{@code /bff/me/**} → {@code /me/**}）。
     *
     * <p>下游由 AS 自服务边界绑定身份租户，BFF 不附加签名租户头；
     * 路径校验 fail-closed：非 {@code /me} 前缀一律拒绝。</p>
     *
     * @param session     当前会话，用于附带持有者令牌
     * @param requestUri  浏览器发起的原始请求路径
     * @param contextPath 应用上下文路径
     * @param method      请求方法
     * @param query       查询串，可为空
     * @param headers     请求头
     * @param body        请求体，无请求体时为空
     * @return 下游响应，状态码与响应头原样透传
     */
    public ResponseEntity<?> forwardSelfService(BffSession session, String requestUri, String contextPath,
                                                HttpMethod method, String query, HttpHeaders headers, byte[] body) {
        return adminApiClient.forward(method, selfServicePath(requestUri, contextPath),
                query, headers, body == null ? new byte[0] : body, session);
    }

    /**
     * 管理Path。
     *
     * <p>A-25（2026-11-05）：在格式校验之上叠加 console allowlist——
     * {@code /admin/api/v1/**}（SDK 面已迁 {@code /internal/api/v1}）、
     * {@code /admin/personal/**}（自服务已迁 {@code /me}）与未登记前缀一律拒绝，
     * 由控制器翻译为 404（不暴露路由存在性）。</p>
     *
     * @param requestUri  浏览器发起的原始请求路径
     * @param contextPath 应用上下文路径
     * @return 字符串结果
     */
    public String adminPath(String requestUri, String contextPath) {
        String prefix = (contextPath == null ? "" : contextPath) + BFF_ADMIN_PREFIX;
        if (requestUri == null || !requestUri.startsWith(prefix)) {
            throw new IllegalArgumentException("Request does not belong to the BFF admin route");
        }
        String adminPath = requestUri.substring(prefix.length());
        if (!adminPath.startsWith("/admin/") || adminPath.contains("..")) {
            throw new IllegalArgumentException("Malformed BFF admin route");
        }
        if (!BffConsolePathPolicy.allows(adminPath)) {
            throw new UnknownAdminRouteException(adminPath);
        }
        return adminPath;
    }

    /**
     * 自服务Path（{@code /bff/me/**} → {@code /me/**}）。
     *
     * @param requestUri  浏览器发起的原始请求路径
     * @param contextPath 应用上下文路径
     * @return 字符串结果
     */
    public String selfServicePath(String requestUri, String contextPath) {
        String prefix = (contextPath == null ? "" : contextPath) + BFF_ADMIN_PREFIX;
        if (requestUri == null || !requestUri.startsWith(prefix)) {
            throw new IllegalArgumentException("Request does not belong to the BFF self-service route");
        }
        String selfServicePath = requestUri.substring(prefix.length());
        if (!selfServicePath.startsWith("/me/") || selfServicePath.contains("..")) {
            throw new IllegalArgumentException("Malformed BFF self-service route");
        }
        return selfServicePath;
    }

    /**
     * 未登记的 console 路径：语义为「代理面不存在」，控制器应翻译为 404。
     */
    public static class UnknownAdminRouteException extends IllegalArgumentException {

        /**
         * UnknownAdminRouteException构造器。
         *
         * @param adminPath 未登记的下游路径
         */
        public UnknownAdminRouteException(String adminPath) {
            super("Admin route is not registered in the BFF console allowlist: " + adminPath);
        }
    }
}
