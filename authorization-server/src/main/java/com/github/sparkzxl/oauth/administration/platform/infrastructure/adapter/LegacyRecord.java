package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

/**
 * <p>
 * 内存中的历史字段记录
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
final class LegacyRecord {
    private final long recordId;
    private final long ownerId;
    private final String tenantId;
    private final String legacyValue;

    LegacyRecord(long recordId, long ownerId, String tenantId, String legacyValue) {
        this.recordId = recordId;
        this.ownerId = ownerId;
        this.tenantId = tenantId;
        this.legacyValue = legacyValue;
    }

    long getRecordId() {
        return recordId;
    }

    long getOwnerId() {
        return ownerId;
    }

    String getTenantId() {
        return tenantId;
    }

    String getLegacyValue() {
        return legacyValue;
    }
}
