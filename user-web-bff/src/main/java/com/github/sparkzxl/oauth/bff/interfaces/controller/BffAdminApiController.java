package com.github.sparkzxl.oauth.bff.interfaces.controller;

import java.io.IOException;
import java.io.InputStream;
import javax.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.bff.application.service.AdminApiProxyApplicationService;
import com.github.sparkzxl.oauth.bff.infrastructure.security.ApolloWebBffAuthenticationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exposes the fixed Administration API surface to the Web BFF. The route is deliberately
 * /**
 * BFF管理Api控制器。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@Slf4j
@RestController
@RequestMapping("/bff")
@ConditionalOnProperty(prefix = "spark-iam.bff", name = "enabled", havingValue = "true")
public class BffAdminApiController {

    private final AdminApiProxyApplicationService adminApiProxyService;

    /**
     * BffAdminApiController构造器。
     *
     * @param adminApiProxyService 管理ApiProxy服务参数
     */
    public BffAdminApiController(AdminApiProxyApplicationService adminApiProxyService) {
        this.adminApiProxyService = adminApiProxyService;
    }

    /**
     * 转发。
     *
     * @param request 请求参数
     * @param headers 请求头参数
     * @return 处理结果
     */
    @RequestMapping(value = "/admin/**", method = {
            RequestMethod.GET,
            RequestMethod.POST,
            RequestMethod.PUT,
            RequestMethod.DELETE})
    public ResponseEntity<?> forward(HttpServletRequest request, @RequestHeader HttpHeaders headers)
            throws IOException {
        Object sessionAttribute = request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE);
        if (!(sessionAttribute instanceof BffSession)) {
            log.warn("BFF admin API accessed without valid session | path={} method={}",
                    request.getRequestURI(), request.getMethod());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        HttpMethod method = HttpMethod.resolve(request.getMethod());
        if (method == null) {
            log.warn("BFF admin API rejected unsupported HTTP method | path={} method={}",
                    request.getRequestURI(), request.getMethod());
            throw new ResponseStatusException(HttpStatus.METHOD_NOT_ALLOWED);
        }
        try {
            return adminApiProxyService.forward((BffSession) sessionAttribute, request.getRequestURI(),
                    request.getContextPath(), method, request.getQueryString(), headers,
                    StreamUtils.copyToByteArray(request.getInputStream()));
        } catch (AdminApiProxyApplicationService.UnknownAdminRouteException exception) {
            // A-25：未登记 console 路径按「代理面不存在」返回 404，不暴露路由存在性
            log.warn("BFF admin API rejected unregistered console path | requestUri={}", request.getRequestURI());
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        } catch (IllegalArgumentException exception) {
            log.warn("BFF admin API rejected malformed admin path | requestUri={}", request.getRequestURI());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * 服务端接片流式代理：请求体不经全量缓冲直传下游接片接口。
     *
     * <p>该精确路径在 BFF 认证过滤器内豁免 CSRF（签名即凭据），但会话契约与
     * 通用代理一致；CSRF 豁免依据见 {@code BffPartUploadPathPolicy}。</p>
     *
     * @param request  请求参数
     * @param headers  请求头参数
     * @return 下游接片响应
     * @throws IOException 读取请求体失败
     */
    @RequestMapping(value = "/admin/file_chunk/multipart/part", method = RequestMethod.PUT)
    public ResponseEntity<?> forwardPartUpload(HttpServletRequest request, @RequestHeader HttpHeaders headers)
            throws IOException {
        Object sessionAttribute = request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE);
        if (!(sessionAttribute instanceof BffSession)) {
            log.warn("BFF part upload accessed without valid session | path={} method={}",
                    request.getRequestURI(), request.getMethod());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        long contentLength = request.getContentLengthLong();
        if (contentLength < 0) {
            throw new ResponseStatusException(HttpStatus.LENGTH_REQUIRED);
        }
        try (InputStream body = request.getInputStream()) {
            return adminApiProxyService.forwardStreaming((BffSession) sessionAttribute,
                    request.getRequestURI(), request.getContextPath(), HttpMethod.PUT,
                    request.getQueryString(), headers, body, contentLength);
        } catch (AdminApiProxyApplicationService.UnknownAdminRouteException exception) {
            log.warn("BFF part upload rejected unregistered console path | requestUri={}", request.getRequestURI());
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        } catch (IllegalArgumentException exception) {
            log.warn("BFF part upload rejected malformed admin path | requestUri={}", request.getRequestURI());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
