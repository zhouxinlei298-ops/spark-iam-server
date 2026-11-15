package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * <p>
 * 附加验证 Challenge 的绑定期望。
 * </p>
 * <p>
 * 绑定租户、客户端、交互、验证方法和投递目标；投递目标只在当次内存执行中使用，
 * 持久化时必须替换为摘要。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Getter
@RequiredArgsConstructor
@Accessors(fluent = true)
public final class VerificationChallengeBinding {

    @NonNull
    private final String tenantId;
    @NonNull
    private final Long userId;
    @NonNull
    private final String clientId;
    @NonNull
    private final String interactionId;
    @NonNull
    private final String method;
    @NonNull
    private final String deliveryTarget;

    /**
     * 计算投递目标的持久化摘要。
     *
     * <p>领域规则：投递目标（手机号等）只允许以摘要形式参与持久化与比对，明文只在当次执行中使用。</p>
     *
     * @return 投递目标摘要
     */
    public VerificationDigest deliveryTargetDigest() {
        return VerificationDigest.of(deliveryTarget);
    }
}
