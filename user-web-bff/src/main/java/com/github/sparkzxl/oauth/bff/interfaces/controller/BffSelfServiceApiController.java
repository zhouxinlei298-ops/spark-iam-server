package com.github.sparkzxl.oauth.bff.interfaces.controller;

import java.io.IOException;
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
 * Exposes the self-service API ({@code /me/**}) to the Web BFF under {@code /bff/me/**}.
 * The route is deliberately narrow: session + CSRF are enforced by the BFF authentication
 * filter, and the proxy only accepts {@code /me} paths（A-24 自服务浏览器代理）.
 * /**
 * BFF自服务Api控制器。
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Slf4j
@RestController
@RequestMapping("/bff")
@ConditionalOnProperty(prefix = "spark-iam.bff", name = "enabled", havingValue = "true")
public class BffSelfServiceApiController {

    private final AdminApiProxyApplicationService adminApiProxyService;

    /**
     * BffSelfServiceApiController构造器。
     *
     * @param adminApiProxyService 管理ApiProxy服务参数
     */
    public BffSelfServiceApiController(AdminApiProxyApplicationService adminApiProxyService) {
        this.adminApiProxyService = adminApiProxyService;
    }

    /**
     * 转发自服务。
     *
     * @param request 请求参数
     * @param headers 请求头参数
     * @return 处理结果
     */
    @RequestMapping(value = "/me/**", method = {
            RequestMethod.GET,
            RequestMethod.POST,
            RequestMethod.PUT,
            RequestMethod.DELETE})
    public ResponseEntity<?> forwardSelfService(HttpServletRequest request, @RequestHeader HttpHeaders headers)
            throws IOException {
        Object sessionAttribute = request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE);
        if (!(sessionAttribute instanceof BffSession)) {
            log.warn("BFF self-service API accessed without valid session | path={} method={}",
                    request.getRequestURI(), request.getMethod());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        HttpMethod method = HttpMethod.resolve(request.getMethod());
        if (method == null) {
            log.warn("BFF self-service API rejected unsupported HTTP method | path={} method={}",
                    request.getRequestURI(), request.getMethod());
            throw new ResponseStatusException(HttpStatus.METHOD_NOT_ALLOWED);
        }
        try {
            return adminApiProxyService.forwardSelfService((BffSession) sessionAttribute,
                    request.getRequestURI(), request.getContextPath(), method, request.getQueryString(),
                    headers, StreamUtils.copyToByteArray(request.getInputStream()));
        } catch (IllegalArgumentException exception) {
            log.warn("BFF self-service API rejected malformed self-service path | requestUri={}",
                    request.getRequestURI());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
