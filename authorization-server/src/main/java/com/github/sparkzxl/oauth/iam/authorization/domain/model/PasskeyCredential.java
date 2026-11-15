package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * <p>
 * Passkey 凭据聚合。
 * </p>
 * <p>
 * 领域规则：
 * <ul>
 *   <li>只有 {@code ACTIVE} 凭据可以用于认证；{@code REVOKED} 后立即失效。</li>
 *   <li>重命名只允许作用于生效中的凭据，名称长度 1..120。</li>
 *   <li>凭据归属由租户与用户共同决定，跨租户或跨用户不可见、不可改。</li>
 * </ul>
 * 并发的重命名与撤销由仓储的条件更新保证。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public final class PasskeyCredential {

    /**
     * 生效中，可用于认证。
     */
    public static final String STATUS_ACTIVE = "ACTIVE";
    /**
     * 已停用。
     */
    public static final String STATUS_DISABLED = "DISABLED";
    /**
     * 已撤销，立即不可用于认证。
     */
    public static final String STATUS_REVOKED = "REVOKED";

    /**
     * 设备名称最大长度。
     */
    private static final int MAX_DEVICE_NAME_LENGTH = 120;

    private final Long id;
    private final String tenantId;
    private final long userId;
    private final String credentialId;
    private final String deviceName;
    private final String rpId;
    private final String status;
    private final LocalDateTime lastUsedAt;
    private final LocalDateTime createdAt;
    private final boolean backupEligible;
    private final boolean backupState;
    private final boolean cloneWarning;
    private final String aaguid;
    private final String attestationType;
    private final String attestationFormat;
    private final String transports;
    private final LocalDateTime cloneWarningAt;

    /**
     * 创建 Passkey 凭据聚合。
     *
     * @param id                主键
     * @param tenantId          租户
     * @param userId            用户
     * @param credentialId      base64url 凭据 ID
     * @param deviceName        设备名称
     * @param rpId              RP ID
     * @param status            状态
     * @param lastUsedAt        最近使用时间
     * @param createdAt         创建时间
     * @param backupEligible    是否允许云备份
     * @param backupState       当前备份状态
     * @param cloneWarning      克隆风险标记
     * @param aaguid            认证器 AAGUID；可为空
     * @param attestationType   Yubico attestation 类型；可为空
     * @param attestationFormat attestation statement fmt；可为空
     * @param transports        注册时上报的 transport；可为空
     * @param cloneWarningAt    首次克隆风险时间；无风险时为空
     * @throws IllegalArgumentException 必填字段为空时抛出
     */
    public PasskeyCredential(Long id, String tenantId, long userId, String credentialId, String deviceName,
                             String rpId, String status, LocalDateTime lastUsedAt, LocalDateTime createdAt,
                             boolean backupEligible,
                             boolean backupState, boolean cloneWarning, String aaguid, String attestationType,
                             String attestationFormat, String transports, LocalDateTime cloneWarningAt) {
        this.id = id;
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId must not be null");
        this.userId = userId;
        this.credentialId = requiredCredentialId(credentialId);
        this.deviceName = deviceName;
        this.rpId = rpId;
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.lastUsedAt = lastUsedAt;
        this.createdAt = createdAt;
        this.backupEligible = backupEligible;
        this.backupState = backupState;
        this.cloneWarning = cloneWarning;
        this.aaguid = normalize(aaguid, 36);
        this.attestationType = normalize(attestationType, 32);
        this.attestationFormat = normalize(attestationFormat, 64);
        this.transports = normalize(transports, 255);
        this.cloneWarningAt = cloneWarningAt;
    }

    /**
     * 判断凭据是否生效。
     *
     * @return 生效时返回 {@code true}
     */
    public boolean isActive() {
        return STATUS_ACTIVE.equals(status);
    }

    /**
     * 判断凭据是否属于给定主体。
     *
     * @param tenantId 租户
     * @param userId   用户
     * @return 归属匹配时返回 {@code true}
     */
    public boolean isOwnedBy(String tenantId, long userId) {
        return this.userId == userId && this.tenantId.equals(tenantId);
    }

    /**
     * 校验并归一化设备名称。
     *
     * @param raw 用户提交的设备名称
     * @return 归一化后的名称
     * @throws IllegalArgumentException 名称为空或超长时抛出
     */
    public static String normalizedDeviceName(String raw) {
        String normalized = raw == null ? null : raw.trim();
        if (normalized == null || normalized.isEmpty() || normalized.length() > MAX_DEVICE_NAME_LENGTH) {
            throw new IllegalArgumentException("deviceName is invalid");
        }
        return normalized;
    }

    private static String requiredCredentialId(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("credentialId must not be blank");
        }
        return value;
    }

    private static String normalize(String value, int maxLength) {
        String normalized = value == null ? null : value.trim();
        if (normalized == null || normalized.isEmpty()) {
            return null;
        }
        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException("passkey read-model metadata is too long");
        }
        return normalized;
    }

    /**
     * 获取主键。
     *
     * @return 主键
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
     * 获取 base64url 凭据 ID。
     *
     * @return 凭据 ID
     */
    public String credentialId() {
        return credentialId;
    }

    /**
     * 获取设备名称。
     *
     * @return 设备名称
     */
    public String deviceName() {
        return deviceName;
    }

    /**
     * 获取 RP ID。
     *
     * @return RP ID
     */
    public String rpId() {
        return rpId;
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
     * 获取最近使用时间。
     *
     * @return 最近使用时间
     */
    public LocalDateTime lastUsedAt() {
        return lastUsedAt;
    }

    /**
     * 获取创建时间。
     *
     * @return 创建时间
     */
    public LocalDateTime createdAt() {
        return createdAt;
    }

    /**
     * 是否允许云备份。
     *
     * @return 允许时返回 {@code true}
     */
    public boolean backupEligible() {
        return backupEligible;
    }

    /**
     * 当前是否处于云备份状态。
     *
     * @return 处于备份状态时返回 {@code true}
     */
    public boolean backupState() {
        return backupState;
    }

    /**
     * 是否存在克隆风险标记。
     *
     * @return 存在标记时返回 {@code true}
     */
    public boolean cloneWarning() {
        return cloneWarning;
    }

    /**
     * 获取认证器 AAGUID。
     *
     * @return AAGUID；历史凭据或缺失时返回 {@code null}
     */
    public String aaguid() {
        return aaguid;
    }

    /**
     * 获取 Yubico attestation 类型。
     *
     * @return 精确类型；历史凭据或缺失时返回 {@code null}
     */
    public String attestationType() {
        return attestationType;
    }

    /**
     * 获取 attestation statement 格式。
     *
     * @return fmt 精确值；历史凭据或缺失时返回 {@code null}
     */
    public String attestationFormat() {
        return attestationFormat;
    }

    /**
     * 获取注册时上报的 transport。
     *
     * @return 逗号分隔 transport；历史凭据或缺失时返回 {@code null}
     */
    public String transports() {
        return transports;
    }

    /**
     * 获取首次克隆风险时间。
     *
     * @return 首次风险时间；尚无风险时返回 {@code null}
     */
    public LocalDateTime cloneWarningAt() {
        return cloneWarningAt;
    }

    /**
     * 获取可选主键。
     *
     * @return 主键可选值
     */
    public Optional<Long> optionalId() {
        return Optional.ofNullable(id);
    }
}
