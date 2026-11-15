package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;

/**
 * <p>
 * 用户附加验证凭据聚合。
 * </p>
 * <p>
 * 领域规则：
 * <ul>
 *   <li>只有 {@code ACTIVE} 凭据可以参与附加验证；未确认绑定（{@code DISABLED} 且未验证）不生效。</li>
 *   <li>连续失败达到 {@link #MAX_CONSECUTIVE_FAILURES} 次即视为锁定，被锁定的凭据不得再参与验证。</li>
 *   <li>凭据只持有密钥与投递目标的密文，以及展示用脱敏目标；明文不得进入本对象。</li>
 * </ul>
 * 并发的状态转换（激活、失败计数、停用）由仓储的条件更新保证。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public final class VerificationCredential {

    /**
     * 已生效，可参与附加验证。
     */
    public static final String STATUS_ACTIVE = "ACTIVE";
    /**
     * 未生效；未验证表示待确认绑定，已验证表示已停用。
     */
    public static final String STATUS_DISABLED = "DISABLED";
    /**
     * 正在退役，不再参与新的附加验证。
     */
    public static final String STATUS_RETIRING = "RETIRING";

    /**
     * 连续失败次数上限，达到即锁定。
     */
    public static final int MAX_CONSECUTIVE_FAILURES = 5;

    private final Long id;
    private final String tenantId;
    private final long userId;
    private final String method;
    private final String instanceId;
    private final String status;
    private final String displayName;
    private final String secretCiphertext;
    private final String targetCiphertext;
    private final String targetMasked;
    private final LocalDateTime verifiedAt;
    private final LocalDateTime lastUsedAt;
    private final int failureCount;
    private final LocalDateTime lockedUntil;

    /**
     * 创建附加验证凭据聚合。
     *
     * @param id               主键；未持久化时为 {@code null}
     * @param tenantId         租户
     * @param userId           用户
     * @param method           附加验证方法
     * @param instanceId       同类型实例标识
     * @param status           状态
     * @param displayName      展示名称
     * @param secretCiphertext 密钥密文
     * @param targetCiphertext 投递目标密文
     * @param targetMasked     脱敏投递目标
     * @param verifiedAt       验证时间
     * @param lastUsedAt       最近使用时间
     * @param failureCount     连续失败次数
     * @param lockedUntil      锁定截止时间
     * @throws IllegalArgumentException 必填字段为空时抛出
     */
    public VerificationCredential(Long id, String tenantId, long userId, String method, String instanceId,
                                  String status, String displayName, String secretCiphertext,
                                  String targetCiphertext, String targetMasked, LocalDateTime verifiedAt,
                                  LocalDateTime lastUsedAt, int failureCount, LocalDateTime lockedUntil) {
        this.id = id;
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId must not be null");
        this.userId = userId;
        this.method = Objects.requireNonNull(method, "method must not be null");
        this.instanceId = Objects.requireNonNull(instanceId, "instanceId must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.displayName = displayName;
        this.secretCiphertext = secretCiphertext;
        this.targetCiphertext = targetCiphertext;
        this.targetMasked = targetMasked;
        this.verifiedAt = verifiedAt;
        this.lastUsedAt = lastUsedAt;
        this.failureCount = Math.max(0, failureCount);
        this.lockedUntil = lockedUntil;
    }

    /**
     * 判断凭据是否已生效。
     *
     * @return 生效时返回 {@code true}
     */
    public boolean isActive() {
        return STATUS_ACTIVE.equals(status);
    }

    /**
     * 判断是否为尚未确认的绑定。
     *
     * @return 未确认绑定时返回 {@code true}
     */
    public boolean isPendingConfirmation() {
        return STATUS_DISABLED.equals(status) && verifiedAt == null;
    }

    /**
     * 判断给定时刻凭据是否被连续失败锁定。
     *
     * @param now 当前时刻
     * @return 锁定截止时间未过或失败次数达到上限时返回 {@code true}
     */
    public boolean isLockedAt(Instant now) {
        if (failureCount >= MAX_CONSECUTIVE_FAILURES) {
            return true;
        }
        if (lockedUntil == null) {
            return false;
        }
        return lockedUntil.atZone(ZoneId.systemDefault()).toInstant().isAfter(now);
    }

    /**
     * 判断凭据是否可用于附加验证。
     *
     * @param now 当前时刻
     * @return 已生效且未锁定时返回 {@code true}
     */
    public boolean isUsableAt(Instant now) {
        return isActive() && !isLockedAt(now);
    }

    /**
     * 判断是否绑定了可用的投递目标。
     *
     * @return 投递目标密文存在时返回 {@code true}
     */
    public boolean hasBoundTarget() {
        return targetCiphertext != null && !targetCiphertext.trim().isEmpty();
    }

    /**
     * 获取主键。
     *
     * @return 主键；未持久化时为 {@code null}
     */
    public Long id() {
        return id;
    }

    /**
     * 获取租户。
     *
     * @return 租户 ID
     */
    public String tenantId() {
        return tenantId;
    }

    /**
     * 获取用户。
     *
     * @return 用户 ID
     */
    public long userId() {
        return userId;
    }

    /**
     * 获取附加验证方法。
     *
     * @return 方法编码
     */
    public String method() {
        return method;
    }

    /**
     * 获取实例标识。
     *
     * @return 实例标识
     */
    public String instanceId() {
        return instanceId;
    }

    /**
     * 获取状态。
     *
     * @return 状态
     */
    public String status() {
        return status;
    }

    /**
     * 获取展示名称。
     *
     * @return 展示名称
     */
    public String displayName() {
        return displayName;
    }

    /**
     * 获取密钥密文。
     *
     * @return 密钥密文
     */
    public String secretCiphertext() {
        return secretCiphertext;
    }

    /**
     * 获取投递目标密文。
     *
     * @return 投递目标密文
     */
    public String targetCiphertext() {
        return targetCiphertext;
    }

    /**
     * 获取脱敏投递目标。
     *
     * @return 脱敏投递目标
     */
    public String targetMasked() {
        return targetMasked;
    }

    /**
     * 获取验证时间。
     *
     * @return 验证时间
     */
    public LocalDateTime verifiedAt() {
        return verifiedAt;
    }

    /**
     * 获取最近使用时间。
     *
     * @return 最近使用时间
     */
    public LocalDateTime lastUsedAt() {
        return lastUsedAt;
    }

    /**
     * 获取连续失败次数。
     *
     * @return 连续失败次数
     */
    public int failureCount() {
        return failureCount;
    }

    /**
     * 获取锁定截止时间。
     *
     * @return 锁定截止时间
     */
    public LocalDateTime lockedUntil() {
        return lockedUntil;
    }
}
