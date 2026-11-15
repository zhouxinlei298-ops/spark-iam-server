package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

/**
 * <p>
 * 跨客户端内省限流扩展点。
 * </p>
 *
 * <p>只有跨越默认范围（调用方与令牌不同 client）且调用方已登记为受信（{@code introspection_caller_trusted=1}）的判定才受限流约束，
 * 用于抑制「把受信调用方变成 token 扫描 oracle」的风险（RFC 7662 §2.1 / §4）。
 * 实现必须在自身不可用时回答 {@code false}（fail-closed）。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
@FunctionalInterface
public interface ApolloIntrospectionRateLimiter {

    /**
     * 判断调用方当前是否仍可发起跨客户端内省
     *
     * @param callerClientId 已验证的调用方客户端 ID
     * @return 未超限返回 {@code true}；超限或限流依赖不可用时返回 {@code false}
     */
    boolean allow(String callerClientId);

    /**
     * 判定调用方当前跨客户端内省额度，并区分超限与依赖不可用。
     *
     * @param callerClientId 已验证的调用方客户端 ID
     * @return 限流判定
     */
    default ApolloIntrospectionRateLimitDecision check(String callerClientId) {
        return allow(callerClientId)
                ? ApolloIntrospectionRateLimitDecision.allow()
                : ApolloIntrospectionRateLimitDecision.rateLimited();
    }
}
