package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.oauth2.client.logout.OidcEndSessionRequest;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import com.github.sparkzxl.iam.bff.BffLogoutTransaction;
import com.github.sparkzxl.iam.bff.BffSignedOutUri;

import java.net.URI;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.iam.bff.BffLogoutTransactionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.ApolloWebBffAuthenticationFilter;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

/**
 * <p>
 * 管理端 OIDC 退出发起与独立回调协调
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @see BffSessionApplicationService
 * @see <a href="https://openid.net/specs/openid-connect-rpinitiated-1_0.html#RPLogout">RP-Initiated Logout 1.0 §2</a>
 * @since 2026-10-09
 */
@Slf4j
public final class BffLogoutApplicationService {

    private static final Duration TRANSACTION_TTL = Duration.ofMinutes(5);
    private static final String BINDING_COOKIE_PREFIX = "apollo-logout-";
    private static final String STATE_PATTERN = "[A-Za-z0-9_-]{43}";

    private final BffProperties properties;
    private final BffLogoutTransactionStore transactions;
    private final BffSessionApplicationService sessionService;
    private final OidcClientRegistrationRepository registrations;
    private final DeploymentContract deploymentContract;
    private final SecureRandom random = new SecureRandom();

    /**
     * 创建管理端退出协调服务。
     *
     * @param properties          BFF Cookie 配置
     * @param transactions   独立于登录会话的回调事务存储
     * @param sessionService 统一的本地退出服务
     * @param registrations  受管 OIDC 客户端注册仓库
     * @param deploymentContract 部署契约
     */
    public BffLogoutApplicationService(BffProperties properties, BffLogoutTransactionStore transactions,
                                       BffSessionApplicationService sessionService,
                                       OidcClientRegistrationRepository registrations,
                                       DeploymentContract deploymentContract) {
        this.properties = properties;
        this.transactions = transactions;
        this.sessionService = sessionService;
        this.registrations = registrations;
        if (deploymentContract == null) {
            throw new IllegalStateException("deployment contract is required");
        }
        this.deploymentContract = deploymentContract;
    }

    /**
     * 发起 OIDC 退出，在本地会话删除后返回浏览器导航地址。
     *
     * <p>由 BFF Filter 验证登录会话及 CSRF。配置缺失或回调材料保存失败时，
     * 仍完成本地退出并返回固定退出页。响应不包含 OAuth Token。</p>
     *
     * @param request  已通过 BFF 会话及 CSRF 校验的请求
     * @param response 用于清理登录 Cookie、设置独立回调 Cookie 的响应
     * @return Provider 退出地址或固定退出页地址；无有效会话时返回 401
     */
    public ResponseEntity<Map<String, String>> initiate(HttpServletRequest request, HttpServletResponse response) {
        Object value = request.getAttribute(ApolloWebBffAuthenticationFilter.BFF_SESSION_ATTRIBUTE);
        if (!(value instanceof BffSession)) {
            return ResponseEntity.status(401).cacheControl(CacheControl.noStore()).build();
        }
        BffSession session = (BffSession) value;
        String state = randomValue();
        // 标准 RP-Initiated Logout：id_token_hint 证明本次退出来自签发该 Token 的同一 SSO 会话。
        // 会话没有 ID Token 时不能伪造 hint，只做本地退出，不向认证中心声明已全局退出。
        String idTokenHint = session.idToken();
        if (idTokenHint == null || idTokenHint.trim().isEmpty()) {
            log.warn("BFF session has no ID Token; OIDC logout cannot be initiated "
                    + "| registrationId={}", session.registrationId());
        }
        URI logoutUri = idTokenHint == null || idTokenHint.trim().isEmpty()
                ? null : managedLogoutUri(session, state, idTokenHint);

        // 1. 本地撤销失败时不能返回 Provider 跳转、创建回调事务或宣称本地已退出。
        try {
            sessionService.logout(request, response);
        } catch (RuntimeException failure) {
            log.warn("BFF local logout failed; OIDC logout will not be initiated | errorType={}",
                    failure.getClass().getSimpleName());
            return ResponseEntity.status(503).cacheControl(CacheControl.noStore()).build();
        }

        // 2. 回调不依赖已删除的登录会话：退出事务只保存 state、浏览器绑定与展示上下文。
        if (logoutUri != null) {
            String browserBinding = randomValue();
            try {
                Instant createdAt = Instant.now();
                transactions.saveIfAbsent(new BffLogoutTransaction(state, browserBinding, createdAt,
                        createdAt.plus(TRANSACTION_TTL), displayTenant()), TRANSACTION_TTL);
                bindingCookie(response, state, browserBinding, TRANSACTION_TTL);
            } catch (RuntimeException exception) {
                // 事务不可用时不能宣称已完成认证中心退出；本地会话已删除，只回中性退出页。
                log.warn("BFF logout transaction unavailable; falling back to local logout | errorType={}",
                        exception.getClass().getSimpleName());
                logoutUri = null;
            }
        }
        URI target = logoutUri == null ? signedOutUri(displayTenant()) : logoutUri;
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Collections.singletonMap("logoutUri", target.toString()));
    }

    /**
     * 验证并消费独立退出回调，导航到中立退出页。
     *
     * <p>不读取登录会话。缺失、过期、重放或浏览器不匹配的回调不产生成功状态，
     * 所有请求均落到固定公开页，不接受用户提供的返回地址。</p>
     *
     * @param state    发起请求时生成的退出状态
     * @param request  携带独立浏览器绑定 Cookie 的请求
     * @param response 用于清理回调 Cookie 的响应
     * @return 固定退出页的 303 重定向
     */
    public ResponseEntity<Void> callback(String state, HttpServletRequest request, HttpServletResponse response) {
        if (validState(state)) {
            try {
                String binding = browserBinding(request, state);
                if (binding != null) {
                    java.util.Optional<BffLogoutTransaction> transaction =
                            transactions.consume(state, binding, Instant.now());
                    if (transaction.isPresent()) {
                        bindingCookie(response, state, "", Duration.ZERO);
                        return ResponseEntity.status(303)
                                .location(BffSignedOutUri.resolve(deploymentContract.browserOrigin(),
                                        transaction.get().displayTenant()))
                                .cacheControl(CacheControl.noStore())
                                .header("Referrer-Policy", "no-referrer").build();
                    }
                }
            } catch (RuntimeException failure) {
                log.warn("BFF logout callback unavailable; returning neutral signed-out | stateValid=true errorType={}",
                        failure.getClass().getSimpleName());
            }
        }
        return ResponseEntity.status(303).location(BffSignedOutUri.resolve(deploymentContract.browserOrigin()))
                .cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer").build();
    }

    private URI managedLogoutUri(BffSession session, String state, String idTokenHint) {
        try {
            return OidcEndSessionRequest.build(registrations.findByRegistrationId(session.registrationId())
                    .orElseThrow(() -> new IllegalStateException("Logout registration missing")).oauth2(),
                    state, idTokenHint);
        } catch (RuntimeException unavailable) {
            // 受管端点不可用时只执行本地退出，公开页不宣称认证中心退出成功。
            log.warn("BFF managed OIDC logout unavailable; falling back to local logout | registrationId={}",
                    session.registrationId(), unavailable);
            return null;
        }
    }

    private URI signedOutUri(String displayTenant) {
        return BffSignedOutUri.resolve(deploymentContract.browserOrigin(), displayTenant);
    }

    private String displayTenant() {
        return BffResponseAssembler.normalizeTenantId(properties.getDefaultTenantId());
    }

    private String randomValue() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private boolean validState(String value) {
        return value != null && value.matches(STATE_PATTERN);
    }

    private String cookieName(String state) {
        return (properties.isCookieSecure() ? "__Host-" : "") + BINDING_COOKIE_PREFIX + state;
    }

    private void bindingCookie(HttpServletResponse response, String state, String binding, Duration ttl) {
        response.addHeader("Set-Cookie", ResponseCookie.from(cookieName(state), binding).httpOnly(true)
                .secure(properties.isCookieSecure()).sameSite("Lax").path("/").maxAge(ttl).build().toString());
    }

    private String browserBinding(HttpServletRequest request, String state) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (cookieName(state).equals(cookie.getName()) && validState(cookie.getValue())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }
}
