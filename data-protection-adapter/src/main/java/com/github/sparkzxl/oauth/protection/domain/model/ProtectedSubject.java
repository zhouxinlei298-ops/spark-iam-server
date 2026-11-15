package com.github.sparkzxl.oauth.protection.domain.model;

/**
 * 保护字段写入主体。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public final class ProtectedSubject {

    private final String tenantId;
    private final String ownerType;
    private final Long ownerId;

    private ProtectedSubject(String tenantId, String ownerType, Long ownerId) {
        if (tenantId == null || tenantId.trim().isEmpty()
                || ownerType == null || ownerType.trim().isEmpty()
                || ownerId == null || ownerId <= 0L) {
            throw new IllegalArgumentException("protected subject is invalid");
        }
        this.tenantId = tenantId.trim();
        this.ownerType = ownerType.trim();
        this.ownerId = ownerId;
    }

    /**
     * 创建保护主体。
     *
     * @param tenantId  租户标识
     * @param ownerType 主体类型
     * @param ownerId   主体标识
     * @return 保护主体
     */
    public static ProtectedSubject of(String tenantId, String ownerType, Long ownerId) {
        return new ProtectedSubject(tenantId, ownerType, ownerId);
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getOwnerType() {
        return ownerType;
    }

    public Long getOwnerId() {
        return ownerId;
    }
}
