package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

/**
 * <p>
 * 跨客户端内省限流判定及其故障分类
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-22
 */
public final class ApolloIntrospectionRateLimitDecision {

    private final boolean unavailable;
    private final boolean allowed;

    private ApolloIntrospectionRateLimitDecision(boolean unavailable, boolean allowed) {
        this.unavailable = unavailable;
        this.allowed = allowed;
    }

    public static ApolloIntrospectionRateLimitDecision allow() {
        return new ApolloIntrospectionRateLimitDecision(false, true);
    }

    public static ApolloIntrospectionRateLimitDecision rateLimited() {
        return new ApolloIntrospectionRateLimitDecision(false, false);
    }

    public static ApolloIntrospectionRateLimitDecision unavailableDecision() {
        return new ApolloIntrospectionRateLimitDecision(true, false);
    }

    public boolean allowed() {
        return allowed;
    }

    public boolean unavailable() {
        return unavailable;
    }
}
