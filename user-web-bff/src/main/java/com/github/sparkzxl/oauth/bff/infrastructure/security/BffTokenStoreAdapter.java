package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.bff.BffServerTokens;
import com.github.sparkzxl.iam.bff.BffTokenStore;

import java.util.Objects;
import java.util.Optional;

/**
 * 把宿主 BFF 会话存储适配为框架窄端口 {@link BffTokenStore}（H02 迁移试点）。
 *
 * <p>令牌更新复用宿主的 {@code updateSessionIfSame} 条件提交：旧执行者携带过期会话写入时失败，
 * 而不是整会话覆盖。适配器不改变宿主现有装配，作为逐步迁移的边界。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
public final class BffTokenStoreAdapter implements BffTokenStore {

    private final BffSessionStore sessions;

    /**
     * 创建适配器。
     *
     * @param sessions 宿主 BFF 会话存储
     */
    public BffTokenStoreAdapter(BffSessionStore sessions) {
        this.sessions = Objects.requireNonNull(sessions, "sessions must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(String sessionId, BffServerTokens tokens) {
        BffSession current = sessions.findSession(sessionId)
                .orElseThrow(() -> new IllegalStateException("session not found: " + sessionId));
        if (!sessions.updateSessionIfSame(current, replace(current, tokens))) {
            throw new IllegalStateException("session changed concurrently: " + sessionId);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public BffServerTokens find(String sessionId) {
        Optional<BffSession> session = sessions.findSession(sessionId);
        return session.map(current -> new BffServerTokens(current.accessToken(),
                current.refreshToken(), current.accessTokenExpiresAt())).orElse(null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void remove(String sessionId) {
        sessions.removeSession(sessionId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean replaceForRefresh(String sessionId, String expectedAccessToken,
                                     BffServerTokens tokens) {
        Optional<BffSession> current = sessions.findSession(sessionId);
        if (!current.isPresent()
                || !Objects.equals(current.get().accessToken(), expectedAccessToken)) {
            return false;
        }
        return sessions.updateSessionIfSame(current.get(), replace(current.get(), tokens));
    }

    private static BffSession replace(BffSession session, BffServerTokens tokens) {
        return new BffSession(session.sessionId(), session.identity(), session.registrationId(),
                session.csrfToken(), tokens.accessToken(), tokens.refreshToken(),
                session.tokenType(), tokens.accessTokenExpiresAt(), session.scopes(),
                session.expiresAt(), session.selectedTenantId(), session.publicHandle(),
                session.createdAt(), session.lastAccessedAt(), session.loginIpAddress(),
                session.loginUserAgent());
    }
}
