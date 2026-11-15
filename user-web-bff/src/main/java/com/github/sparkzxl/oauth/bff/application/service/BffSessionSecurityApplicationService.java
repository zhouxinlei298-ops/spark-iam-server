package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.bff.BffCsrfTokenService;
import com.github.sparkzxl.iam.core.observability.IamEventCategory;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEvents;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.bff.domain.policy.BffClientDeviceInfo;
import com.github.sparkzxl.oauth.bff.domain.policy.BffObservabilityOperation;
import com.github.sparkzxl.oauth.bff.infrastructure.security.ApolloWebBffAuthenticationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffClientRequestEvidence;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionCookieService;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

/**
 * BFF 会话安全服务
 *
 * <p>面向当前认证用户的应用会话管理。所有操作都以请求中解析出的会话为锚点：
 * 查询与撤销一律经由主体二级索引限定在本主体名下，天然构成所有权边界；
 * 对外只暴露不透明的 publicHandle，绝不下发原始 sessionId。
 * 撤销会话时同步撤销其持有的 Access/Refresh Token。</p>
 *
 * <p>BFF 会话与授权服务器 SSO 会话保持生命周期弱耦合：此处撤销 BFF 会话不会触碰
 * SSO 会话状态，反之亦然。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@Slf4j
public class BffSessionSecurityApplicationService {

    private final BffSessionStore sessionStore;
    private final BffSessionCookieService cookieService;
    private final BffSessionTokenRevocationSupport tokenRevocationSupport;
    private final BffCsrfTokenService tokenService;
    private final IamObservabilityEventListener observabilityListener;

    /**
     * BffSessionSecurityApplicationService构造器。
     *
     * @param sessionStore           会话存储参数
     * @param cookieService          cookie服务参数
     * @param tokenRevocationSupport 令牌Revocation支持参数
     * @param tokenService           令牌服务参数
     * @param observabilityListener  observability监听器参数
     */
    public BffSessionSecurityApplicationService(BffSessionStore sessionStore,
                                                BffSessionCookieService cookieService,
                                                BffSessionTokenRevocationSupport tokenRevocationSupport,
                                                BffCsrfTokenService tokenService,
                                                IamObservabilityEventListener observabilityListener) {
        this.sessionStore = sessionStore;
        this.cookieService = cookieService;
        this.tokenRevocationSupport = tokenRevocationSupport;
        this.tokenService = tokenService;
        this.observabilityListener = observabilityListener == null
                ? IamObservabilityEventListener.NO_OP : observabilityListener;
    }

    /**
     * 列出当前主体的全部活跃会话
     *
     * <p>当前会话必然包含并置顶标记；无安全元数据的存量会话在首次访问时被就地补齐
     * （滚动升级收敛），不具备 publicHandle 的会话不进入列表。</p>
     *
     * @param request 已由 BFF 认证过滤器写入会话属性的当前请求
     * @return 会话列表视图；无有效会话时返回 401
     */
    public ResponseEntity<Map<String, Object>> listSessions(HttpServletRequest request) {
        BffSession current = currentSession(request);
        if (current == null) {
            return ResponseEntity.status(401).cacheControl(CacheControl.noStore()).build();
        }
        BffSession effective = ensureSessionSecurityMetadata(current, request);
        List<BffSession> sessions = new ArrayList<>(sessionStore.findSessionsBySubject(effective.subject()));
        if (sessions.stream().noneMatch(session -> session.sessionId().equals(effective.sessionId()))) {
            sessions.add(effective);
        }
        sessions.removeIf(session -> !session.hasPublicHandle());
        // 当前会话置顶，其余按最近访问时间倒序，让"最可疑的失联设备"排在前面。
        sessions.sort(Comparator
                .comparing((BffSession session) -> session.sessionId().equals(effective.sessionId())).reversed()
                .thenComparing(Comparator
                        .comparing(BffSession::lastAccessedAt, Comparator.nullsLast(Comparator.reverseOrder()))));
        List<Map<String, Object>> views = new ArrayList<>();
        for (BffSession session : sessions) {
            views.add(view(session, session.sessionId().equals(effective.sessionId())));
        }
        publish(BffObservabilityOperation.BFF_SESSION_SECURITY_LISTED, effective, "sessions=" + views.size());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("current", effective.publicHandle());
        body.put("sessions", views);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    /**
     * 按 publicHandle 撤销当前主体的一个会话
     *
     * <p>目标只在主体自己的会话集合内查找，即使伪造他人 handle 也只会得到 404。
     * 撤销当前会话等价于本地登出，需同步清掉浏览器 Cookie。</p>
     *
     * @param request      已由 BFF 认证过滤器写入会话属性的当前请求
     * @param response     用于撤销当前会话时清除 Cookie
     * @param publicHandle 会话管理视图下发的不透明句柄
     * @return 成功返回 204；无有效会话 401、句柄缺失 400、句柄不存在或不属于当前主体 404
     */
    public ResponseEntity<Void> revokeSession(HttpServletRequest request, HttpServletResponse response,
                                              String publicHandle) {
        BffSession current = currentSession(request);
        if (current == null) {
            return ResponseEntity.status(401).cacheControl(CacheControl.noStore()).build();
        }
        if (publicHandle == null || publicHandle.trim().isEmpty()) {
            return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
        }
        BffSession effective = ensureSessionSecurityMetadata(current, request);
        boolean revokingCurrentSession = publicHandle.equals(effective.publicHandle());
        BffSession target = revokingCurrentSession ? effective : findByPublicHandle(effective.subject(), publicHandle);
        if (target == null) {
            return ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
        }
        revokeSession(target);
        if (revokingCurrentSession) {
            cookieService.clear(response);
        }
        publish(BffObservabilityOperation.BFF_SESSION_REVOKED, target,
                "current=" + revokingCurrentSession + " handle=" + publicHandle);
        log.info("BFF session revoked via session management | subject={} current={}",
                effective.subject(), revokingCurrentSession);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    /**
     * 撤销当前主体的全部其他会话
     *
     * <p>发起请求的当前会话永不删除，保证执行"退出其他设备"的浏览器保持登录。</p>
     *
     * @param request 已由 BFF 认证过滤器写入会话属性的当前请求
     * @return 实际撤销数量；无有效会话时返回 401
     */
    public ResponseEntity<Map<String, Object>> revokeOtherSessions(HttpServletRequest request) {
        BffSession current = currentSession(request);
        if (current == null) {
            return ResponseEntity.status(401).cacheControl(CacheControl.noStore()).build();
        }
        BffSession effective = ensureSessionSecurityMetadata(current, request);
        int revokedCount = 0;
        for (BffSession session : sessionStore.findSessionsBySubject(effective.subject())) {
            if (session.sessionId().equals(effective.sessionId())) {
                continue;
            }
            revokeSession(session);
            revokedCount++;
        }
        publish(BffObservabilityOperation.BFF_SESSION_OTHERS_REVOKED, effective, "revokedSessions=" + revokedCount);
        log.info("BFF other sessions revoked via session management | subject={} revokedSessions={}",
                effective.subject(), revokedCount);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("revoked", revokedCount);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    /**
     * 终止单个会话：撤销令牌并移除会话（含主体索引条目）
     *
     * @param session 待撤销的目标会话
     */
    private void revokeSession(BffSession session) {
        tokenRevocationSupport.revokeQuietly(session);
        sessionStore.removeSession(session.sessionId());
    }

    /**
     * 在主体自己的会话集合内按 publicHandle 查找目标
     *
     * @param subject      当前主体
     * @param publicHandle 待撤销的不透明句柄
     * @return 目标会话；不存在或属于其他主体时返回 null
     */
    private BffSession findByPublicHandle(String subject, String publicHandle) {
        return sessionStore.findSessionsBySubject(subject).stream()
                .filter(BffSession::hasPublicHandle)
                .filter(session -> publicHandle.equals(session.publicHandle()))
                .findFirst()
                .orElse(null);
    }

    /**
     * 补齐存量会话缺失的安全元数据
     *
     * <p>功能上线前创建的会话没有 publicHandle，无法参与会话管理；首次请求时以当前请求
     * 证据就地补齐并回写存储，滚动升级无需等会话自然过期即可收敛。</p>
     *
     * @param current 当前请求的会话
     * @param request 用于补采客户端证据的当前请求
     * @return 带完整安全元数据的会话
     */
    private BffSession ensureSessionSecurityMetadata(BffSession current, HttpServletRequest request) {
        if (current.hasPublicHandle()) {
            return current;
        }
        Instant now = Instant.now();
        BffSession healed = current.withSessionSecurityMetadata(tokenService.generate(), now, now,
                BffClientRequestEvidence.clientIp(request), BffClientRequestEvidence.userAgent(request));
        if (!sessionStore.updateSessionIfSame(current, healed)) {
            return current;
        }
        return healed;
    }

    /**
     * 构建单个会话的展示视图
     *
     * <p>IP 与 User-Agent 在此处脱敏，原始值不出存储。</p>
     *
     * @param session 目标会话
     * @param current 是否为发起请求的当前会话
     * @return 展示视图
     */
    private Map<String, Object> view(BffSession session, boolean current) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("publicHandle", session.publicHandle());
        view.put("current", current);
        view.put("browser", BffClientDeviceInfo.browserName(session.loginUserAgent()));
        view.put("operatingSystem", BffClientDeviceInfo.operatingSystem(session.loginUserAgent()));
        view.put("mobile", BffClientDeviceInfo.mobileDevice(session.loginUserAgent()));
        view.put("maskedIp", BffClientDeviceInfo.maskedIp(session.loginIpAddress()));
        view.put("createdAt", isoOrNull(session.createdAt()));
        view.put("lastAccessedAt", isoOrNull(session.lastAccessedAt()));
        return view;
    }

    private String isoOrNull(Instant instant) {
        return instant == null ? null : instant.toString();
    }

    private BffSession currentSession(HttpServletRequest request) {
        Object attribute = request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE);
        return attribute instanceof BffSession ? (BffSession) attribute : null;
    }

    /**
     * 发布会话管理可观测事件
     *
     * <p>明细只包含主体、注册与不透明句柄等非敏感字段，不落 sessionId 与令牌。</p>
     *
     * @param operation 可观测操作
     * @param session   操作锚点会话
     * @param detail    非敏感明细描述
     */
    private void publish(BffObservabilityOperation operation, BffSession session, String detail) {
        Map<String, String> attributes = IamObservabilityEvents.attributes();
        attributes.put("subject", session.subject());
        attributes.put("registrationId", session.registrationId());
        attributes.put("detail", detail);
        IamObservabilityEvents.publish(observabilityListener, IamEventCategory.SESSION_LIFECYCLE,
                operation.value(), null, IamEventResult.SUCCESS, null,
                "BFF session management operation", attributes);
    }
}
