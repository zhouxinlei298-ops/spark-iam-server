package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.bff.BffAuthenticationFailure;
import com.github.sparkzxl.iam.bff.BffCsrfTokenService;
import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvents;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.spring.web.bff.BffAuthenticationRejection;
import com.github.sparkzxl.iam.spring.web.bff.BffServletAuthenticationFlow;
import com.github.sparkzxl.oauth.bff.application.service.BffSessionRefreshResult;
import com.github.sparkzxl.oauth.bff.application.service.BffTokenApplicationService;
import com.github.sparkzxl.oauth.bff.domain.policy.BffObservabilityOperation;
import com.github.sparkzxl.oauth.bff.domain.policy.BffPartUploadPathPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;

/**
 * BFF 会话认证 Filter。
 *
 * <p>流程（会话读取、刷新、保护路径、CSRF、拒绝响应）已提取到框架
 * {@link BffServletAuthenticationFlow}；本类只提供宿主适配器与观测。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-17
 */
public final class ApolloWebBffAuthenticationFilter implements Filter {

    public static final String BFF_SESSION_ATTRIBUTE = "apollo.bff.session";
    public static final String BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE = "apollo.bff.authenticated_identity";

    private static final Logger log = LoggerFactory.getLogger(ApolloWebBffAuthenticationFilter.class);

    private final BffSessionStore sessionStore;
    private final BffSessionCookieService cookieService;
    private final BffTokenApplicationService tokenApplicationService;
    private final BffCsrfTokenService csrfTokenService;
    private IamObservabilityEventListener observabilityListener = IamObservabilityEventListener.NO_OP;
    private final BffServletAuthenticationFlow<BffSession> flow;

    /**
     * 创建 BFF 认证过滤器。
     *
     * @param sessionStore           会话存储
     * @param cookieService          会话 Cookie 服务
     * @param tokenApplicationService 令牌刷新服务
     * @param csrfTokenService       CSRF 令牌服务
     */
    public ApolloWebBffAuthenticationFilter(BffSessionStore sessionStore,
                                            BffSessionCookieService cookieService,
                                            BffTokenApplicationService tokenApplicationService,
                                            BffCsrfTokenService csrfTokenService) {
        this(sessionStore, cookieService, IamObservabilityEventListener.NO_OP,
                tokenApplicationService, csrfTokenService);
    }

    /**
     * 创建 BFF 认证过滤器（含观测监听器）。
     *
     * @param sessionStore            会话存储
     * @param cookieService           会话 Cookie 服务
     * @param observabilityListener   观测监听器
     * @param tokenApplicationService 令牌刷新服务
     * @param csrfTokenService        CSRF 令牌服务
     */
    public ApolloWebBffAuthenticationFilter(BffSessionStore sessionStore,
                                            BffSessionCookieService cookieService,
                                            IamObservabilityEventListener observabilityListener,
                                            BffTokenApplicationService tokenApplicationService,
                                            BffCsrfTokenService csrfTokenService) {
        this.observabilityListener = observabilityListener == null
                ? IamObservabilityEventListener.NO_OP : observabilityListener;
        this.sessionStore = sessionStore;
        this.cookieService = cookieService;
        this.tokenApplicationService = tokenApplicationService;
        this.csrfTokenService = csrfTokenService;
        this.flow = new BffServletAuthenticationFlow<>(new BffServletAuthenticationFlow.Ports<BffSession>() {
            @Override
            public Optional<String> readSessionId(HttpServletRequest request) {
                return cookieService.readSessionId(request);
            }

            @Override
            public Optional<BffSession> load(String sessionId) {
                return sessionStore.findSession(sessionId);
            }

            @Override
            public BffServletAuthenticationFlow.RefreshResult<BffSession> refresh(BffSession session) {
                BffSessionRefreshResult result = tokenApplicationService.refreshIfNecessary(session);
                return BffServletAuthenticationFlow.RefreshResult.<BffSession>of(result.session().orElse(null),
                        result.shouldClearSessionCookie());
            }

            @Override
            public String csrfToken(BffSession session) {
                return session.csrfToken();
            }

            @Override
            public void attach(HttpServletRequest request, BffSession session) {
                request.setAttribute(BFF_SESSION_ATTRIBUTE, session);
                request.setAttribute(BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE, session.identity());
            }

            @Override
            public void clearSessionCookie(HttpServletResponse response) {
                cookieService.clear(response);
            }

            @Override
            public void onSessionMiss(HttpServletRequest request) {
                log.warn("BFF session cookie references no active session | path={} method={}",
                        request.getRequestURI(), request.getMethod());
                Map<String, String> attrs = IamObservabilityEvents.attributes();
                attrs.put("path", request.getRequestURI());
                attrs.put("method", request.getMethod());
                IamObservabilityEvents.publish(observabilityListener,
                        IamEventCategory.SESSION_LIFECYCLE,
                        BffObservabilityOperation.BFF_SESSION_MISS.value(),
                        null, IamEventResult.WARNING, "session_not_found",
                        "BFF session cookie present but session not found in store", attrs);
            }

            @Override
            public void onRejected(HttpServletRequest request, BffAuthenticationFailure failure) {
                Map<String, String> attrs = IamObservabilityEvents.attributes();
                attrs.put("path", request.getRequestURI());
                attrs.put("method", request.getMethod());
                attrs.put("status", String.valueOf(failure.status()));
                IamObservabilityEvents.publish(observabilityListener,
                        IamEventCategory.SESSION_LIFECYCLE, failure.operation(),
                        null, IamEventResult.WARNING, failure.description(),
                        "BFF authentication rejected", attrs);
            }
        }, csrfTokenService);
    }

    /**
     * 设置观测监听器。
     *
     * @param listener 监听器
     */
    public void setObservabilityListener(IamObservabilityEventListener listener) {
        this.observabilityListener = listener == null ? IamObservabilityEventListener.NO_OP : listener;
    }

    /**
     * 服务端接片请求豁免 CSRF 头校验，但保持完整 BFF 会话契约：
     * 会话读取、按需刷新、请求属性绑定与 401 拒绝与通用流程一致。
     * 豁免依据见 {@link BffPartUploadPathPolicy}（签名即凭据，S3 预签名同语义）。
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
        if (BffPartUploadPathPolicy.isPartUpload(
                request.getMethod(), request.getRequestURI(), request.getContextPath())) {
            if (!processPartUpload(request, response)) {
                return;
            }
            chain.doFilter(request, response);
            return;
        }
        if (!flow.process(request, response)) {
            return;
        }
        chain.doFilter(request, response);
    }

    /**
     * 处理接片请求的会话契约；返回 false 表示已写出 401 拒绝响应。
     *
     * @param request  HTTP请求
     * @param response HTTP响应
     * @return 继续过滤链返回 true
     * @throws IOException 写拒绝响应失败
     */
    private boolean processPartUpload(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        Optional<String> sessionId = cookieService.readSessionId(request);
        Optional<BffSession> session = sessionId.flatMap(sessionStore::findSession);
        if (sessionId.isPresent() && !session.isPresent()) {
            log.warn("BFF session cookie references no active session | path={} method={}",
                    request.getRequestURI(), request.getMethod());
        }
        if (!session.isPresent()) {
            BffAuthenticationRejection.reject(response, BffAuthenticationFailure.SESSION_UNAUTHORIZED);
            return false;
        }
        BffSessionRefreshResult refreshed = tokenApplicationService.refreshIfNecessary(session.get());
        if (refreshed.shouldClearSessionCookie()) {
            cookieService.clear(response);
        }
        BffSession current = refreshed.session().orElse(session.get());
        request.setAttribute(BFF_SESSION_ATTRIBUTE, current);
        request.setAttribute(BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE, current.identity());
        return true;
    }
}
