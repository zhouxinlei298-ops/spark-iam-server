package com.github.sparkzxl.oauth.iam.authorization.domain.model;

/**
 * <p>
 * Challenge 生命周期状态。
 * </p>
 * <p>
 * 领域规则：Challenge 只能从 {@code PENDING} 原子进入 {@code VERIFYING}，一次验证尝试必然消费原
 * Challenge（成功 {@code CONSUMED}，失败 {@code FAILED}／达到尝试上限 {@code LOCKED}），过期由
 * {@code EXPIRED} 表达。用户重试必须重新签发 Challenge。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public enum ChallengeStatus {

    /**
     * 已签发，等待原子认领。
     */
    PENDING,
    /**
     * 已被某节点原子认领，正在验证。
     */
    VERIFYING,
    /**
     * 已成功消费。
     */
    CONSUMED,
    /**
     * 已过期。
     */
    EXPIRED,
    /**
     * 验证失败。
     */
    FAILED,
    /**
     * 连续尝试超限后锁定。
     */
    LOCKED;

    /**
     * 获取持久化值。
     *
     * @return 状态名
     */
    public String value() {
        return name();
    }
}
