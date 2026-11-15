package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvents;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.spring.web.sso.SsoSessionAuthenticationFilter;
import com.github.sparkzxl.iam.spring.web.sso.SsoSessionCookieService;
import com.github.sparkzxl.iam.sso.SsoSessionService;
import java.io.IOException;
import javax.servlet.*;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.springframework.beans.factory.ObjectProvider;

/**
 * ApolloSSO租户Isolation过滤器。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
public class ApolloSsoTenantIsolationFilter implements Filter {

    static final String DEFAULT_TENANT = "master";

    private final ObjectProvider<SsoSessionCookieService> cookieServiceProvider;
    private final ObjectProvider<SsoSessionService> sessionServiceProvider;
    private final ObjectProvider<IamObservabilityEventListener> observabilityListenerProvider;
    private final ApolloProtocolPolicyService protocolPolicyService;
    private final IamAuditEventPublisher auditEventPublisher;
    private final SecurityAuditReferenceHasher referenceHasher;
    @Getter
    private final String authorizePath;

    /**
     * ApolloSsoTenantIsolationFilter构造器。
     *
     * @param cookieServiceProvider         cookie服务提供方参数
     * @param sessionServiceProvider        会话服务提供方参数
     * @param observabilityListenerProvider observability监听器提供方参数
     * @param protocolPolicyService         协议策略服务参数
     * @param authorizePath                 authorizePath参数
     * @param auditEventPublishers          审计事件Publishers参数
     */
    public ApolloSsoTenantIsolationFilter(ObjectProvider<SsoSessionCookieService> cookieServiceProvider,
                                          ObjectProvider<SsoSessionService> sessionServiceProvider,
                                          ObjectProvider<IamObservabilityEventListener> observabilityListenerProvider,
                                          ApolloProtocolPolicyService protocolPolicyService,
                                          String authorizePath,
                                          IamAuditEventPublisher... auditEventPublishers) {
        this(cookieServiceProvider, sessionServiceProvider, observabilityListenerProvider, protocolPolicyService,
                authorizePath, SecurityAuditReferenceHasher.NO_OP, auditEventPublishers);
    }

    /**
     * 创建跨租户 SSO 隔离过滤器。
     *
     * @param cookieServiceProvider         SSO Cookie 服务
     * @param sessionServiceProvider        SSO 会话服务
     * @param observabilityListenerProvider 普通可观测事件监听器
     * @param protocolPolicyService         协议策略服务
     * @param authorizePath                 授权端点路径
     * @param referenceHasher               审计 opaque 引用器
     * @param auditEventPublishers          可靠安全审计发布器
     */
    public ApolloSsoTenantIsolationFilter(ObjectProvider<SsoSessionCookieService> cookieServiceProvider,
                                          ObjectProvider<SsoSessionService> sessionServiceProvider,
                                          ObjectProvider<IamObservabilityEventListener> observabilityListenerProvider,
                                          ApolloProtocolPolicyService protocolPolicyService,
                                          String authorizePath,
                                          SecurityAuditReferenceHasher referenceHasher,
                                          IamAuditEventPublisher... auditEventPublishers) {
        this.cookieServiceProvider = cookieServiceProvider;
        this.sessionServiceProvider = sessionServiceProvider;
        this.observabilityListenerProvider = observabilityListenerProvider;
        this.protocolPolicyService = protocolPolicyService;
        this.authorizePath = authorizePath;
        this.referenceHasher = referenceHasher == null ? SecurityAuditReferenceHasher.NO_OP : referenceHasher;
        this.auditEventPublisher = auditEventPublishers == null || auditEventPublishers.length == 0
                ? IamAuditEventPublisher.NO_OP : auditEventPublishers[0] == null
                                                 ? IamAuditEventPublisher.NO_OP : auditEventPublishers[0];
    }

    /**
     * 排序。
     *
     * @return 受影响行数
     */
    public int order() {
        return org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 22;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain chain)
            throws IOException, ServletException {
        if (servletRequest instanceof HttpServletRequest && servletResponse instanceof HttpServletResponse) {
            HttpServletRequest request = (HttpServletRequest) servletRequest;
            HttpServletResponse response = (HttpServletResponse) servletResponse;
            if (isAuthorizeRequest(request)) {
                enforceTenantMatch(request, response);
            }
        }
        chain.doFilter(servletRequest, servletResponse);
    }

    private boolean isAuthorizeRequest(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path != null && path.equals(authorizePath);
    }

    private void enforceTenantMatch(HttpServletRequest request, HttpServletResponse response) {
        AuthenticatedIdentity identity = (AuthenticatedIdentity)
                request.getAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE);
        if (identity == null || identity.principal() == null) {
            return;
        }
        OauthContext context = OauthContextHolder.current().orElse(null);
        String clientTenant = resolveClientTenant(context);
        if (clientTenant == null) {
            // 未知客户端：交由授权流程拒绝请求。
            return;
        }
        String sessionTenant = identity.principal().tenantId();
        if (StringUtils.isBlank(sessionTenant)) {
            sessionTenant = DEFAULT_TENANT;
        }
        if (context == null || context.tenantId() == null) {
            revokeRestoredIdentity(request, response, identity, context, sessionTenant, clientTenant);
            return;
        }
        if (protocolPolicyService.evaluateSso(sessionTenant).isDenied()) {
            revokeRestoredIdentity(request, response, identity, context, sessionTenant, clientTenant);
            return;
        }
        if (!sessionTenant.equals(clientTenant)) {
            revokeRestoredIdentity(request, response, identity, context, sessionTenant, clientTenant);
        }
    }

    private String resolveClientTenant(OauthContext context) {
        if (context == null) {
            return null;
        }
        if (context.tenantId() != null) {
            return context.tenantId().value();
        }
        return context.attribute(ApolloOauthContextBinder.TENANT_ID_KEY);
    }

    private void revokeRestoredIdentity(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticatedIdentity identity, OauthContext context,
                                        String sessionTenant, String clientTenant) {
        SsoSessionCookieService cookieService = cookieServiceProvider.getIfAvailable();
        SsoSessionService sessionService = sessionServiceProvider.getIfAvailable();
        if (cookieService == null || sessionService == null) {
            throw new IllegalStateException("cross-tenant SSO session revocation is unavailable");
        }
        String sessionId = cookieService.readSessionId(request)
                .orElseThrow(() -> new IllegalStateException("restored SSO session has no cookie reference"));
        sessionService.revoke(sessionId);
        request.removeAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_IDENTITY_ATTRIBUTE);
        request.removeAttribute(SsoSessionAuthenticationFilter.AUTHENTICATED_SUBJECT_ATTRIBUTE);
        cookieService.clear(response);
        log.warn("Revoked cross-tenant SSO session: session tenant [{}] does not match client tenant [{}] for client",
                sessionTenant, clientTenant);
        java.util.Map<String, String> attrs = IamObservabilityEvents.attributes();
        attrs.put("session_tenant", sessionTenant);
        attrs.put("client_tenant", clientTenant);
        IamObservabilityEvents.publish(observabilityListenerProvider.getIfAvailable(),
                IamEventCategory.SESSION_LIFECYCLE, "sso-tenant-isolation-revoke",
                null, IamEventResult.WARNING, "tenant_mismatch",
                "Cross-tenant SSO session revoked on authorization endpoint", attrs);
        auditEventPublisher.publish(IamAuditEvent.builder(IamAuditEventType.CROSS_TENANT_SESSION_REJECTED,
                        IamAuditEventResult.DENIED)
                .tenantId(TenantId.of(clientTenant))
                .clientId(context == null ? null : context.clientId())
                .actorRef(referenceHasher.reference(identity.principal().subject()))
                .correlationId(CorrelationContext.current())
                .attribute(IamAuditAttribute.REASON_CODE, "cross_tenant_denied")
                .build());
    }
}
