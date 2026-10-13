package org.apollo.oauth.bff.infrastructure.security;

import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.iam.bff.BffCsrfTokenService;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ParameterNames;
import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvents;
import com.google.common.collect.Maps;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import javax.servlet.*;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.bff.application.service.BffSessionRefreshResult;
import org.apollo.oauth.bff.application.service.BffTokenApplicationService;
import org.apollo.oauth.bff.domain.policy.BffObservabilityOperation;
import org.springframework.http.HttpMethod;

/**
 * 验证管理端 BFF 会话与非幂等请求的 CSRF，保持退出回调独立于登录会话。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
@Slf4j
public final class ApolloWebBffAuthenticationFilter implements Filter {

    public static final String BFF_SESSION_ATTRIBUTE = "apollo.bff.session";
    public static final String BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE = "apollo.bff.authenticated_identity";
    private static final String CSRF_HEADER = "X-CSRF-Token";
    private static final String NO_STORE = "no-store";

    private final BffSessionStore sessionStore;
    private final BffSessionCookieService cookieService;
    private final BffTokenApplicationService tokenApplicationService;
    private final BffCsrfTokenService csrfTokenService;
    private IamObservabilityEventListener observabilityListener = IamObservabilityEventListener.NO_OP;

    /**
     * ApolloWebBffAuthenticationFilter构造器。
     *
     * @param sessionStore            会话存储参数
     * @param cookieService           cookie服务参数
     * @param observabilityListener   observability监听器参数
     * @param tokenApplicationService 令牌应用服务参数
     * @param csrfTokenService        csrf令牌服务参数
     */
    public ApolloWebBffAuthenticationFilter(BffSessionStore sessionStore,
                                            BffSessionCookieService cookieService,
                                            IamObservabilityEventListener observabilityListener,
                                            BffTokenApplicationService tokenApplicationService,
                                            BffCsrfTokenService csrfTokenService) {
        this.sessionStore = sessionStore;
        this.cookieService = cookieService;
        this.observabilityListener = observabilityListener == null
                ? IamObservabilityEventListener.NO_OP : observabilityListener;
        this.tokenApplicationService = tokenApplicationService;
        this.csrfTokenService = csrfTokenService;
    }

    /**
     * 设置Observability监听器。
     *
     * @param listener 监听器参数
     */
    public void setObservabilityListener(IamObservabilityEventListener listener) {
        this.observabilityListener = listener == null ? IamObservabilityEventListener.NO_OP : listener;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain chain)
            throws IOException, ServletException {
        if (!(servletRequest instanceof HttpServletRequest) || !(servletResponse instanceof HttpServletResponse)) {
            chain.doFilter(servletRequest, servletResponse);
            return;
        }
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;

        String path = request.getRequestURI();
        Optional<String> sessionId = cookieService.readSessionId(request);
        Optional<BffSession> session = sessionId.flatMap(sessionStore::findSession);
        if (session.isPresent() && requiresAccessToken(path)) {
            BffSessionRefreshResult refreshResult = refreshSession(session.get());
            session = refreshResult.session();
            if (refreshResult.shouldClearSessionCookie()) {
                cookieService.clear(response);
            }
        }
        if (sessionId.isPresent() && !session.isPresent()) {
            log.warn("BFF session cookie references no active session | path={} method={} subjectCookie=present sessionStore=miss",
                    request.getRequestURI(), request.getMethod());
            java.util.Map<String, String> attrs = IamObservabilityEvents.attributes();
            attrs.put("path", request.getRequestURI());
            attrs.put("method", request.getMethod());
            IamObservabilityEvents.publish(observabilityListener,
                    IamEventCategory.SESSION_LIFECYCLE, BffObservabilityOperation.BFF_SESSION_MISS.value(),
                    null, IamEventResult.WARNING, "session_not_found",
                    "BFF session cookie present but session not found in store", attrs);
        }
        if (session.isPresent()) {
            BffSession bffSession = session.get();
            request.setAttribute(BFF_SESSION_ATTRIBUTE, bffSession);
            request.setAttribute(BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE, bffSession.identity());
        }

        if (isProtectedBffPath(path)) {
            if (!session.isPresent()) {
                reject(request, response, BffAuthenticationFailure.SESSION_UNAUTHORIZED);
                return;
            }
            if (!isSafeMethod(request.getMethod()) && !validCsrf(request, session.get())) {
                reject(request, response, BffAuthenticationFailure.CSRF_FORBIDDEN);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean isProtectedBffPath(String path) {
        return path != null && (path.startsWith("/bff/admin/") || path.equals("/bff/change-tenant") || path.equals("/bff/logout-oidc")
                || path.equals("/bff/context-tenant") || path.startsWith("/bff/security/"));
    }

    private boolean requiresAccessToken(String path) {
        return path != null && (path.startsWith("/bff/admin/")
                || path.equals("/bff/session")
                || path.equals("/bff/context-tenant"));
    }

    private BffSessionRefreshResult refreshSession(BffSession session) {
        return tokenApplicationService.refreshIfNecessary(session);
    }

    private boolean isSafeMethod(String method) {
        if (method == null) {
            return false;
        }
        HttpMethod httpMethod = HttpMethod.resolve(method);
        return HttpMethod.GET == httpMethod || HttpMethod.HEAD == httpMethod || HttpMethod.OPTIONS == httpMethod;
    }

    private boolean validCsrf(HttpServletRequest request, BffSession session) {
        String actual = request.getHeader(CSRF_HEADER);
        if (StringUtils.isBlank(actual)) {
            return false;
        }
        return csrfTokenService.matches(session.csrfToken(), actual);
    }

    private void reject(HttpServletRequest request, HttpServletResponse response,
                        BffAuthenticationFailure failure) throws IOException {
        log.warn("BFF authentication rejected | path={} method={} status={} hasSession={}",
                request.getRequestURI(), request.getMethod(), failure.status(),
                request.getAttribute(BFF_SESSION_ATTRIBUTE) != null);
        java.util.Map<String, String> attrs = IamObservabilityEvents.attributes();
        attrs.put("path", request.getRequestURI());
        attrs.put("method", request.getMethod());
        attrs.put("status", String.valueOf(failure.status()));
        IamObservabilityEvents.publish(observabilityListener,
                IamEventCategory.SESSION_LIFECYCLE, failure.operation(),
                null, IamEventResult.WARNING, failure.description(),
                "BFF authentication rejected", attrs);
        response.setStatus(failure.status());
        response.setHeader(HttpHeaders.CACHE_CONTROL, NO_STORE);
        // OAuth2 错误响应体，便于 http-client 将 401/403 与通用 HTTP 错误区分开。
        response.setContentType("application/json;charset=UTF-8");
        Map<String, String> errReject = Maps.newHashMap();
        errReject.put(OAuth2ParameterNames.ERROR, failure.oauthError());
        errReject.put(OAuth2ParameterNames.ERROR_DESCRIPTION, failure.description());
        response.getWriter().write(JsonUtils.getJson().toJson(errReject));
    }

    /**
     * HTTP请求头。
     *
     * @author zhouxinlei
     * @since 2026-08-17
     */
    private static final class HttpHeaders {
        static final String CACHE_CONTROL = "Cache-Control";

        private HttpHeaders() {
        }
    }
}
