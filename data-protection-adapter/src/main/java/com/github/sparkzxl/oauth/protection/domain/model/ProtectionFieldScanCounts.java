package com.github.sparkzxl.oauth.protection.domain.model;

/**
 * 单个受保护字段的 SQL 聚合事实。
 *
 * @param ownerCount             当前租户下业务主体总数
 * @param protectedBusinessCount 业务列非空且为保护信封的主体数
 * @param plainBusinessCount     业务列非空且不是保护信封的主体数
 * @param projectionCount        保护投影行数
 * @param completeProjectionCount 必填投影元数据和精确索引完整的投影行数
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectionFieldScanCounts {

    private final long ownerCount;
    private final long protectedBusinessCount;
    private final long plainBusinessCount;
    private final long projectionCount;
    private final long completeProjectionCount;

    /**
     * 创建扫描计数。
     *
     * @param ownerCount              业务主体总数
     * @param protectedBusinessCount  受保护业务主体数
     * @param plainBusinessCount      明文业务主体数
     * @param projectionCount         投影行数
     * @param completeProjectionCount 完整投影行数
     */
    public ProtectionFieldScanCounts(long ownerCount, long protectedBusinessCount,
                                     long plainBusinessCount, long projectionCount,
                                     long completeProjectionCount) {
        if (ownerCount < 0 || protectedBusinessCount < 0 || plainBusinessCount < 0
                || projectionCount < 0 || completeProjectionCount < 0) {
            throw new IllegalArgumentException("protection field scan counts cannot be negative");
        }
        this.ownerCount = ownerCount;
        this.protectedBusinessCount = protectedBusinessCount;
        this.plainBusinessCount = plainBusinessCount;
        this.projectionCount = projectionCount;
        this.completeProjectionCount = completeProjectionCount;
    }

    public long getOwnerCount() {
        return ownerCount;
    }

    public long getProtectedBusinessCount() {
        return protectedBusinessCount;
    }

    public long getPlainBusinessCount() {
        return plainBusinessCount;
    }

    public long getProjectionCount() {
        return projectionCount;
    }

    public long getCompleteProjectionCount() {
        return completeProjectionCount;
    }
}
