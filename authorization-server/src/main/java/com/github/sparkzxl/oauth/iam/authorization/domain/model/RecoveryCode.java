package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import java.util.Objects;

/**
 * <p>
 * 一次性恢复码领域对象。
 * </p>
 * <p>
 * 领域规则：只保存摘要；每行只能被消费一次；撤销后不可再用。原子的一次性状态转换由
 * {@code RecoveryCodeRepository#consumeActive} 的条件更新保证，本对象负责表达规则与状态语义，
 * 不负责并发控制。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public final class RecoveryCode {

    /**
     * 未使用，可用于附加验证。
     */
    public static final String STATUS_ACTIVE = "ACTIVE";
    /**
     * 已被一次性消费。
     */
    public static final String STATUS_USED = "USED";
    /**
     * 已被批量撤销。
     */
    public static final String STATUS_DISABLED = "DISABLED";

    private final VerificationDigest digest;
    private final String status;

    /**
     * 创建恢复码领域对象。
     *
     * @param digest 恢复码摘要
     * @param status 状态
     * @throws IllegalArgumentException 参数为空时抛出
     */
    public RecoveryCode(VerificationDigest digest, String status) {
        this.digest = Objects.requireNonNull(digest, "digest must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    /**
     * 创建未使用恢复码。
     *
     * @param digest 恢复码摘要
     * @return 未使用状态的恢复码
     */
    public static RecoveryCode active(VerificationDigest digest) {
        return new RecoveryCode(digest, STATUS_ACTIVE);
    }

    /**
     * 判断该恢复码是否仍可用于一次性验证。
     *
     * @return 未使用时返回 {@code true}
     */
    public boolean isUsable() {
        return STATUS_ACTIVE.equals(status);
    }

    /**
     * 判断是否为已消费状态。
     *
     * @return 已消费时返回 {@code true}
     */
    public boolean isUsed() {
        return STATUS_USED.equals(status);
    }

    /**
     * 获取恢复码摘要。
     *
     * @return 摘要
     */
    public VerificationDigest digest() {
        return digest;
    }

    /**
     * 获取状态。
     *
     * @return 状态
     */
    public String status() {
        return status;
    }
}
