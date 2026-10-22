package org.apollo.oauth.iam.authorization.infrastructure.introspection;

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
     * 调用方与令牌同租户，命中默认范围。
     */
    SAME_TENANT(true),

    /**
     * 命中显式 client 允许集合。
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
     * 跨租户，超出默认范围。
     */
    TENANT_MISMATCH(false),

    /**
     * 令牌所属客户端未登记或缺少租户属性，无法判定范围。
     */
    UNKNOWN_CLIENT(false),

    /**
     * 目标客户端不在显式允许集合内。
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
