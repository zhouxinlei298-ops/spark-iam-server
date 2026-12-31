package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvents;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;

import java.util.Map;
import java.util.Optional;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.bff.domain.policy.BffObservabilityOperation;
import com.github.sparkzxl.oauth.bff.infrastructure.security.*;
import com.github.sparkzxl.oauth.bff.infrastructure.sensitiveoperation.SensitiveOperationInvalidationClient;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * BFF会话应用服务。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
@Slf4j
public class BffSessionApplicationService {

    private final BffSessionStore bffSessionStore;
    private final BffSessionCookieService bffSessionCookieService;
    private final BffSessionTokenRevocationSupport tokenRevocationSupport;
    private final IamObservabilityEventListener observabilityListener;
    private final BffResponseAssembler responseAssembler;
    private final TenantSwitchApplicationService tenantSwitchApplicationService;
    private final SensitiveOperationInvalidationClient sensitiveOperationInvalidationClient;

    /**
     * BffSessionApplicationService构造器。
     *
     * @param bffSessionStore                BFF 会话存储
     * @param bffSessionCookieService        BFF 会话 Cookie 读写服务
     * @param tokenRevocationSupport         令牌撤销支持
     * @param observabilityListener          可观测性事件监听器，可为空
     * @param responseAssembler              响应组装器
     * @param tenantSwitchApplicationService 租户切换服务，用于判断能否切换租户
     * @param invalidationClient             敏感操作作废客户端参数；{@code null} 表示未装配
     */
    public BffSessionApplicationService(BffSessionStore bffSessionStore,
                                        BffSessionCookieService bffSessionCookieService,
                                        BffSessionTokenRevocationSupport tokenRevocationSupport,
                                        IamObservabilityEventListener observabilityListener,
                                        BffResponseAssembler responseAssembler,
                                        TenantSwitchApplicationService tenantSwitchApplicationService,
                                        SensitiveOperationInvalidationClient invalidationClient) {
        this.bffSessionStore = bffSessionStore;
        this.bffSessionCookieService = bffSessionCookieService;
        this.tokenRevocationSupport = tokenRevocationSupport;
        this.observabilityListener = observabilityListener == null
                ? IamObservabilityEventListener.NO_OP : observabilityListener;
        this.responseAssembler = responseAssembler;
        this.tenantSwitchApplicationService = tenantSwitchApplicationService;
        this.sensitiveOperationInvalidationClient = invalidationClient;
    }

    /**
     * 会话。
     *
     * @param request  当前请求，从中读取认证过滤器写入的会话属性
     * @param response 当前响应，会话失效时用于清理 Cookie
     * @return 会话信息；未登录或会话失效时返回 401 并清除会话
     */
    public ResponseEntity<?> session(HttpServletRequest request, HttpServletResponse response) {
        Object identityAttribute = request.getAttribute(SparkWebBffAuthenticationFilter.BFF_AUTHENTICATED_IDENTITY_ATTRIBUTE);
        Object sessionAttribute = request.getAttribute(SparkWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE);
        if (!(identityAttribute instanceof AuthenticatedIdentity) || !(sessionAttribute instanceof BffSession)) {
            log.warn("BFF session endpoint accessed without valid identity | path=/bff/session hasIdentity={} hasSession={}",
                    identityAttribute instanceof AuthenticatedIdentity, sessionAttribute instanceof BffSession);
            IamObservabilityEvents.publish(observabilityListener, IamEventCategory.SESSION_LIFECYCLE,
                    BffObservabilityOperation.BFF_SESSION_INVALID.value(), null, IamEventResult.WARNING, "session_invalid",
                    "BFF session endpoint accessed without valid identity",
                    IamObservabilityEvents.attributes());
            clearSession(request, response);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .cacheControl(CacheControl.noStore())
                    .build();
        }
        AuthenticatedIdentity identity = (AuthenticatedIdentity) identityAttribute;
        BffSession bffSession = (BffSession) sessionAttribute;
        Map<String, Object> body;
        try {
            body = responseAssembler.sessionBody(identity, bffSession,
                    tenantSwitchApplicationService.canSwitchTenant(bffSession));
        } catch (RuntimeException exception) {
            // 会话装配的任何异常都按"会话不可用"统一处理：终止本地会话并返回 401，让前端走静默重新认证，
            // 不把内部失败暴露成 500（前端拿到 500 会停在无法恢复的错误页）。
            log.error("BFF session assembly failed; terminating the BFF session | registrationId={} subject={}",
                    bffSession.registrationId(), bffSession.identity().principal().subject(), exception);
            Map<String, String> attributes = IamObservabilityEvents.attributes();
            attributes.put("registrationId", bffSession.registrationId());
            attributes.put("subject", bffSession.identity().principal().subject());
            IamObservabilityEvents.publish(observabilityListener, IamEventCategory.SESSION_LIFECYCLE,
                    BffObservabilityOperation.BFF_SESSION_ASSEMBLY_FAILED.value(), null, IamEventResult.WARNING, "session_assembly_failed",
                    "BFF session assembly failed; the local session was terminated", attributes);
            clearSession(request, response);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .cacheControl(CacheControl.noStore())
                    .build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    /**
     * 幂等退出管理端本地会话，不直接清理认证中心 SSO。
     *
     * @param request  携带本地会话 Cookie 的请求
     * @param response 用于清理本地会话 Cookie 的响应
     * @return 无缓存的 204 响应
     */
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        log.info("BFF local logout requested");
        boolean activeSessionFound = clearSession(request, response);
        log.info("BFF local logout completed | activeSessionFound={}", activeSessionFound);
        Map<String, String> attributes = IamObservabilityEvents.attributes();
        attributes.put("activeSessionFound", String.valueOf(activeSessionFound));
        IamObservabilityEvents.publish(observabilityListener, IamEventCategory.SESSION_LIFECYCLE,
                BffObservabilityOperation.BFF_SESSION_LOGGED_OUT.value(), null, IamEventResult.SUCCESS, null,
                "BFF session logged out", attributes);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    private boolean clearSession(HttpServletRequest request, HttpServletResponse response) {
        Optional<String> sessionId = bffSessionCookieService.readSessionId(request);
        boolean activeSessionFound = false;
        if (sessionId.isPresent()) {
            Optional<BffSession> session = bffSessionStore.findSession(sessionId.get());
            // 本地会话先失效，避免远端撤销请求延迟期间仍可使用登录会话。
            bffSessionStore.removeSession(sessionId.get());
            bffSessionCookieService.clear(response);
            if (session.isPresent()) {
                activeSessionFound = true;
                tokenRevocationSupport.revokeQuietly(session.get());
                // 敏感操作上下文作废（051 B7）：登出后该主体的活跃挑战与未消费证据一律失效。
                invalidateSensitiveOperationContextQuietly(
                        session.get().identity().principal().subject());
            }
            return activeSessionFound;
        }
        bffSessionCookieService.clear(response);
        return activeSessionFound;
    }

    private void invalidateSensitiveOperationContextQuietly(String subject) {
        if (sensitiveOperationInvalidationClient == null) {
            // 051 评审修复：装配缺失时显式留痕，B7 静默失效不再不可见。
            log.warn("BFF sensitive operation invalidation client is not assembled; "
                    + "context invalidation skipped (TTL backstop only)");
            return;
        }
        try {
            sensitiveOperationInvalidationClient.invalidateForSubject(subject);
        } catch (RuntimeException exception) {
            // 尽力而为：作废失败不阻断登出，挑战与证据由 TTL 兜底。
            log.warn("BFF sensitive operation context invalidation failed | errorType={}",
                    exception.getClass().getSimpleName());
        }
    }
}
