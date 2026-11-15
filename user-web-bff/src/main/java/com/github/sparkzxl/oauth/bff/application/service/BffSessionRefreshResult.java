package com.github.sparkzxl.oauth.bff.application.service;

import java.util.Optional;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;

/**
 * BFF会话刷新结果。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
public final class BffSessionRefreshResult {

    private final BffSession session;
    private final boolean clearSessionCookie;

    private BffSessionRefreshResult(BffSession session, boolean clearSessionCookie) {
        this.session = session;
        this.clearSessionCookie = clearSessionCookie;
    }

    /**
     * 解析d。
     *
     * @param session 会话参数
     * @return 处理结果
     */
    public static BffSessionRefreshResult resolved(BffSession session) {
        return new BffSessionRefreshResult(session, false);
    }

    /**
     * 已失效。
     *
     * @return 处理结果
     */
    public static BffSessionRefreshResult invalidated() {
        return new BffSessionRefreshResult(null, true);
    }

    /**
     * 延迟处理。
     *
     * @return 处理结果
     */
    public static BffSessionRefreshResult deferred() {
        return new BffSessionRefreshResult(null, false);
    }

    /**
     * 会话。
     *
     * @return 查询结果，可能为空
     */
    public Optional<BffSession> session() {
        return Optional.ofNullable(session);
    }

    /**
     * should清理会话Cookie。
     *
     * @return 是否成功
     */
    public boolean shouldClearSessionCookie() {
        return clearSessionCookie;
    }
}
