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
public final class SparkIntrospectionRateLimitDecision {

    private final boolean unavailable;
    private final boolean allowed;

    private SparkIntrospectionRateLimitDecision(boolean unavailable, boolean allowed) {
        this.unavailable = unavailable;
        this.allowed = allowed;
    }

    public static SparkIntrospectionRateLimitDecision allow() {
        return new SparkIntrospectionRateLimitDecision(false, true);
    }

    public static SparkIntrospectionRateLimitDecision rateLimited() {
        return new SparkIntrospectionRateLimitDecision(false, false);
    }

    public static SparkIntrospectionRateLimitDecision unavailableDecision() {
        return new SparkIntrospectionRateLimitDecision(true, false);
    }

    public boolean allowed() {
        return allowed;
    }

    public boolean unavailable() {
        return unavailable;
    }
}
