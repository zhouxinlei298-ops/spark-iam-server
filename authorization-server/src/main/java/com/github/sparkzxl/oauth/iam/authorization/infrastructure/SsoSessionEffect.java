package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.spring.web.sso.SsoSessionCookieService;
import com.github.sparkzxl.iam.sso.SsoSession;
import com.github.sparkzxl.iam.sso.SsoSessionService;
import java.time.Duration;
import java.util.Optional;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;

/**
 * <p>
 * 将成功响应计划与 SSO 副作用分离的统一执行器。
 * </p>
 *
 * <p>调用方先完成授权领域结果和 {@link ResponseEntity} 构建，再调用本执行器执行
 * Session create/rotate 与 Cookie 写入。Cookie 写入同步失败时，对新建 Session 执行
 * {@code revoke} 补偿；rotate 已通过 Store 原子替换，Cookie 失败时 revoke 新会话。
 * {@code socialCallback}、{@code resume}、{@code completeMfa} 统一走本执行器。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-07 18:30:00
 */
@Slf4j
public class SsoSessionEffect {

    private final SsoSessionService ssoSessionService;
    private final SsoSessionCookieService ssoSessionCookieService;

    /**
     * 创建执行器。
     *
     * @param ssoSessionServiceProvider       SSO 会话服务，可能不可用
     * @param ssoSessionCookieServiceProvider Cookie 写入服务，可能不可用
     */
    public SsoSessionEffect(ObjectProvider<SsoSessionService> ssoSessionServiceProvider,
                            ObjectProvider<SsoSessionCookieService> ssoSessionCookieServiceProvider) {
        this.ssoSessionService = ssoSessionServiceProvider.getIfAvailable();
        this.ssoSessionCookieService = ssoSessionCookieServiceProvider.getIfAvailable();
    }

    /**
     * 在成功响应计划之后执行新建会话 + Cookie 写入。
     *
     * <p>Cookie 写入失败时对新建 Session 执行 {@code revoke} 补偿，然后重新抛出异常
     * 由 Advice 统一处理。</p>
     *
     * @param response HTTP 响应
     * @param identity 已认证身份
     */
    public void applyCreate(HttpServletResponse response, AuthenticatedIdentity identity) {
        applyCreate(response, identity, null);
    }

    /**
     * 在成功响应计划之后执行指定生命周期的会话创建 + Cookie 写入。
     *
     * @param response           HTTP 响应
     * @param identity           已认证身份
     * @param rememberMeLifetime 服务端校验后的 remember-me 生命周期
     */
    public void applyCreate(HttpServletResponse response, AuthenticatedIdentity identity,
                            Duration rememberMeLifetime) {
        applyCreate(response, identity, null, rememberMeLifetime);
    }

    /**
     * 在成功响应计划之后执行指定生命周期的会话创建 + Cookie 写入，并保存执行链累积的可信因子证据。
     *
     * <p>证据随会话保存后，后续 SSO 复用可以把该证据交给执行链，从而在不重复要求认证的前提下
     * 还原已达成等级（等级仍由证据推导，不读取自报声明）。证据为空时按普通会话创建。</p>
     *
     * @param response           HTTP 响应
     * @param identity           已认证身份
     * @param factorEvidence     执行链累积的可信因子证据；可为 {@code null}
     * @param rememberMeLifetime 服务端校验后的 remember-me 生命周期
     */
    public void applyCreate(HttpServletResponse response, AuthenticatedIdentity identity,
                            java.util.List<com.github.sparkzxl.iam.core.assurance.FactorEvidence> factorEvidence,
                            Duration rememberMeLifetime) {
        if (!isActive() || identity == null) {
            return;
        }
        // 授权阶段已把服务端 SSO 会话标识（sid）写入身份快照：已有同主体会话时直接复用，
        // 否则用同一标识建立会话，保证 ID Token 的 sid 与实际会话一致（退出时据此绑定）。
        String providerSessionId = providerSessionId(identity);
        if (providerSessionId != null) {
            Optional<SsoSession> current = ssoSessionService.resolve(providerSessionId);
            if (current.isPresent() && sameSubject(current.get(), identity)) {
                ssoSessionCookieService.write(response, current.get());
                return;
            }
            SsoSession created = ssoSessionService.createWithId(identity, factorEvidence,
                    rememberMeLifetime, providerSessionId);
            writeWithCompensation(response, created);
            return;
        }
        SsoSession session = rememberMeLifetime == null
                ? ssoSessionService.create(identity, factorEvidence, null)
                : ssoSessionService.create(identity, factorEvidence, rememberMeLifetime);
        writeWithCompensation(response, session);
    }

    private static String providerSessionId(AuthenticatedIdentity identity) {
        if (identity.claims() == null) {
            return null;
        }
        Object value = identity.claims()
                .get(com.github.sparkzxl.iam.oidc.client.OidcParameterNames.SESSION_ID);
        return value instanceof String && !((String) value).trim().isEmpty() ? (String) value : null;
    }

    private static boolean sameSubject(SsoSession session, AuthenticatedIdentity identity) {
        return session != null && session.identity() != null
                && session.identity().principal() != null && identity.principal() != null
                && StringUtils.equals(session.identity().principal().subject(),
                identity.principal().subject())
                && StringUtils.equals(session.identity().principal().tenantId(),
                identity.principal().tenantId());
    }

    /**
     * 在成功响应计划之后执行会话轮换（或回退新建）+ Cookie 写入。
     *
     * <p>优先 rotate 当前 Cookie 会话；rotate 返回空（旧会话不存在/过期/异主体）时回退新建。
     * Cookie 写入失败时 revoke 刚创建或轮换出的会话。</p>
     *
     * @param request  HTTP 请求，用于读取当前会话 Cookie
     * @param response HTTP 响应
     * @param identity 已验证身份
     */
    public void applyRotate(HttpServletRequest request, HttpServletResponse response,
                            AuthenticatedIdentity identity) {
        applyRotate(request, response, identity, null);
    }

    /**
     * 在成功响应计划之后按 remember-me 意图重建会话并写入 Cookie。
     *
     * @param request            HTTP 请求，用于读取当前会话 Cookie
     * @param response           HTTP 响应
     * @param identity           已验证身份
     * @param rememberMeLifetime 服务端校验后的 remember-me 生命周期
     */
    public void applyRotate(HttpServletRequest request, HttpServletResponse response,
                            AuthenticatedIdentity identity, Duration rememberMeLifetime) {
        if (!isActive() || identity == null) {
            return;
        }
        Optional<String> currentSessionId = ssoSessionCookieService.readSessionId(request);
        if (currentSessionId.isPresent() && rememberMeLifetime != null) {
            replaceAuthenticatedSession(response, currentSessionId.get(), identity,
                    rememberMeLifetime);
            return;
        }
        if (currentSessionId.isPresent()) {
            Optional<SsoSession> rotated = ssoSessionService.rotate(currentSessionId.get(), identity);
            if (rotated.isPresent()) {
                writeWithCompensation(response, rotated.get());
                return;
            }
        }
        SsoSession session = ssoSessionService.create(identity);
        writeWithCompensation(response, session);
    }

    private void replaceAuthenticatedSession(HttpServletResponse response,
                                             String currentSessionId, AuthenticatedIdentity identity,
                                             Duration rememberMeLifetime) {
        String tenantId = identity.principal() == null ? null : identity.principal().tenantId();
        String subject = identity.principal() == null ? null : identity.principal().subject();
        Optional<SsoSession> current = ssoSessionService.resolve(currentSessionId);
        if (current.isPresent()
                && current.get().identity().principal() != null
                && subject != null
                && subject.equals(current.get().identity().principal().subject())
                && StringUtils.equals(tenantId, current.get().identity().principal().tenantId())) {
            ssoSessionService.revoke(currentSessionId);
        }
        SsoSession session = ssoSessionService.create(identity, rememberMeLifetime);
        writeWithCompensation(response, session);
    }

    private boolean isActive() {
        return ssoSessionService != null && ssoSessionCookieService != null;
    }

    private void writeWithCompensation(HttpServletResponse response, SsoSession session) {
        try {
            ssoSessionCookieService.write(response, session);
        } catch (RuntimeException ex) {
            log.warn("SSO cookie write failed; revoking newly created or rotated session to compensate", ex);
            ssoSessionService.revoke(session.id());
            throw ex;
        }
    }
}
