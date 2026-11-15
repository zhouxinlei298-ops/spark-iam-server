package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

/**
 * <p>
 * 一次跨客户端内省范围判定的结果分类。
 * </p>
 *
 * <p>分类只进入审计与日志，不进入协议响应：对调用方而言，不允许自省与未知令牌
 * 都必须表现为 {@code {"active": false}}（RFC 7662 §2.2）。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
public enum ApolloIntrospectionScopeOutcome {

    /**
     * 目标应用内省范围登记放行（保留历史审计枚举名）。
     */
    CLIENT_ALLOW_LIST(true),

    /**
     * 受信调用方绑定了该 token 的授权资源（{@code caller-audience-match}）。
     */
    CALLER_AUDIENCE_MATCH(true),

    /**
     * 开启了受众匹配规则，但调用方未绑定该 token 的授权资源。
     */
    AUDIENCE_MISMATCH(false),

    /**
     * 目标应用未登记允许被内省。
     */
    OUTSIDE_SCOPE(false),

    /**
     * 跨客户端自省触发限流。
     */
    RATE_LIMITED(false),

    /**
     * 跨客户端内省限流依赖不可用；协议仍按 RFC 7662 fail-closed 为 active=false。
     */
    RATE_LIMITER_UNAVAILABLE(false);

    private final boolean allowed;

    ApolloIntrospectionScopeOutcome(boolean allowed) {
        this.allowed = allowed;
    }

    /**
     * 判定结果是否允许返回令牌状态
     *
     * @return 允许时返回 {@code true}
     */
    public boolean allowed() {
        return allowed;
    }
}
