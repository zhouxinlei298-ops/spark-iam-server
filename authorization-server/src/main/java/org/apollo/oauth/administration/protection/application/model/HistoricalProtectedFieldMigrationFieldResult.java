package org.apollo.oauth.administration.protection.application.model;

/**
 * 历史受保护字段迁移的单字段安全展示结果，仅包含字段编码和聚合计数。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
public class HistoricalProtectedFieldMigrationFieldResult {

    /**
     * 保护主体类型，例如 USER、ORGANIZATION。
     */
    private final String ownerType;

    /**
     * SDK 保护字段编码；该编码不是动态属性物理存储编码。
     */
    private final String fieldCode;

    /**
     * 本次触发执行的批次数。
     */
    private final int batches;

    /**
     * 本次触发扫描的历史记录数。
     */
    private final int scanned;

    /**
     * 本次触发完成迁移的历史记录数。
     */
    private final int migrated;

    /**
     * 因业务值并发变化而跳过的记录数。
     */
    private final int skippedConcurrentChange;
    private final int alreadyHandled;

    /**
     * 已有完整 ADP 保护结果、未参与本次迁移的记录数。
     */
    private final int alreadyProtected;

    /**
     * 空字符串已清理为 NULL 的记录数。
     */
    private final int blankNormalized;

    /**
     * 原值为 NULL、无需迁移的记录数。
     */
    private final int noMigrationRequired;

    /**
     * 未知格式被隔离的记录数；隔离明细只保存在服务端隔离表。
     */
    private final int isolated;

    /**
     * 该字段历史数据是否已经扫描完毕。
     */
    private final boolean exhausted;

    /**
     * 该字段本次触发是否失败；响应不携带失败异常或历史值。
     */
    private final boolean failed;

    HistoricalProtectedFieldMigrationFieldResult(String ownerType, String fieldCode, int batches, int scanned,
                                                 int migrated, int skippedConcurrentChange, int isolated,
                                                 boolean exhausted, boolean failed) {
        this(ownerType, fieldCode, batches, scanned, migrated, skippedConcurrentChange, 0, isolated, exhausted, failed);
    }

    HistoricalProtectedFieldMigrationFieldResult(String ownerType, String fieldCode, int batches, int scanned,
                                                 int migrated, int skippedConcurrentChange, int alreadyHandled,
                                                 int isolated, boolean exhausted, boolean failed) {
        this(ownerType, fieldCode, batches, scanned, migrated, skippedConcurrentChange, alreadyHandled,
                alreadyHandled, 0, 0, isolated, exhausted, failed);
    }

    HistoricalProtectedFieldMigrationFieldResult(String ownerType, String fieldCode, int batches, int scanned,
                                                 int migrated, int skippedConcurrentChange, int alreadyHandled,
                                                 int alreadyProtected, int blankNormalized,
                                                 int noMigrationRequired, int isolated, boolean exhausted,
                                                 boolean failed) {
        this.ownerType = ownerType;
        this.fieldCode = fieldCode;
        this.batches = batches;
        this.scanned = scanned;
        this.migrated = migrated;
        this.skippedConcurrentChange = skippedConcurrentChange;
        this.alreadyHandled = alreadyHandled;
        this.alreadyProtected = alreadyProtected;
        this.blankNormalized = blankNormalized;
        this.noMigrationRequired = noMigrationRequired;
        this.isolated = isolated;
        this.exhausted = exhausted;
        this.failed = failed;
    }

    /**
     * 获取所有者类型。
     *
     * @return 字符串结果
     */
    public String getOwnerType() {
        return ownerType;
    }

    /**
     * 获取字段编码。
     *
     * @return 字符串结果
     */
    public String getFieldCode() {
        return fieldCode;
    }

    /**
     * 获取Batches。
     *
     * @return 受影响行数
     */
    public int getBatches() {
        return batches;
    }

    /**
     * 获取Scanned。
     *
     * @return 受影响行数
     */
    public int getScanned() {
        return scanned;
    }

    /**
     * 获取Migrated。
     *
     * @return 受影响行数
     */
    public int getMigrated() {
        return migrated;
    }

    /**
     * 获取SkippedConcurrent变更。
     *
     * @return 受影响行数
     */
    public int getSkippedConcurrentChange() {
        return skippedConcurrentChange;
    }

    /**
     * 获取AlreadyHandled。
     *
     * @return 受影响行数
     */
    public int getAlreadyHandled() {
        return alreadyHandled;
    }

    /**
     * 获取Already保护。
     *
     * @return 受影响行数
     */
    public int getAlreadyProtected() {
        return alreadyProtected;
    }

    /**
     * 获取BlankNormalized。
     *
     * @return 受影响行数
     */
    public int getBlankNormalized() {
        return blankNormalized;
    }

    /**
     * 获取No迁移必填。
     *
     * @return 受影响行数
     */
    public int getNoMigrationRequired() {
        return noMigrationRequired;
    }

    /**
     * 获取Isolated。
     *
     * @return 受影响行数
     */
    public int getIsolated() {
        return isolated;
    }

    /**
     * 判断Exhausted。
     *
     * @return 是否成功
     */
    public boolean isExhausted() {
        return exhausted;
    }

    /**
     * 判断失败。
     *
     * @return 是否成功
     */
    public boolean isFailed() {
        return failed;
    }
}
