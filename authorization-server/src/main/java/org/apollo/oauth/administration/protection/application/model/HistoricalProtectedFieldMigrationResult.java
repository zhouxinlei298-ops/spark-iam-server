package org.apollo.oauth.administration.protection.application.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationCycleResult;

/**
 * 历史受保护字段手动触发的安全响应。
 *
 * <p>响应只暴露迁移状态、低敏计数和 SDK 保护字段编码，禁止携带明文、密文、掩码、
 * 精确索引值或动态属性物理存储编码。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
public class HistoricalProtectedFieldMigrationResult {

    /**
     * LOCK_BUSY、COMPLETED（扫描完成且无待处理项）、PARTIAL（存在并发跳过/隔离/失败）或 FAILED。
     */
    private final String status;

    /**
     * 是否获得跨实例迁移锁；false 表示已有实例正在执行。
     */
    private final boolean lockAcquired;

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
     * 未知格式被隔离的记录数。
     */
    private final int isolated;

    /**
     * 失败的保护字段数量。
     */
    private final int failedFields;

    /**
     * 每个保护字段的聚合计数。
     */
    private final List<HistoricalProtectedFieldMigrationFieldResult> fieldResults;

    HistoricalProtectedFieldMigrationResult(String status, boolean lockAcquired, int scanned, int migrated,
                                            int skippedConcurrentChange, int isolated, int failedFields,
                                            List<HistoricalProtectedFieldMigrationFieldResult> fieldResults) {
        this(status, lockAcquired, scanned, migrated, skippedConcurrentChange, 0, isolated, failedFields,
                fieldResults);
    }

    HistoricalProtectedFieldMigrationResult(String status, boolean lockAcquired, int scanned, int migrated,
                                            int skippedConcurrentChange, int alreadyHandled, int isolated,
                                            int failedFields, List<HistoricalProtectedFieldMigrationFieldResult> fieldResults) {
        this(status, lockAcquired, scanned, migrated, skippedConcurrentChange, alreadyHandled, alreadyHandled,
                0, 0, isolated, failedFields, fieldResults);
    }

    HistoricalProtectedFieldMigrationResult(String status, boolean lockAcquired, int scanned, int migrated,
                                            int skippedConcurrentChange, int alreadyHandled, int alreadyProtected,
                                            int blankNormalized, int noMigrationRequired, int isolated,
                                            int failedFields, List<HistoricalProtectedFieldMigrationFieldResult> fieldResults) {
        this.status = status;
        this.lockAcquired = lockAcquired;
        this.scanned = scanned;
        this.migrated = migrated;
        this.skippedConcurrentChange = skippedConcurrentChange;
        this.alreadyHandled = alreadyHandled;
        this.alreadyProtected = alreadyProtected;
        this.blankNormalized = blankNormalized;
        this.noMigrationRequired = noMigrationRequired;
        this.isolated = isolated;
        this.failedFields = failedFields;
        this.fieldResults = Collections.unmodifiableList(new ArrayList<>(fieldResults));
    }

    /**
     * 将协调器内部结果转换为接口安全响应；调用方不得把异常信息混入该对象。
     *
     * @param result 结果参数
     * @return 处理结果
     */
    public static HistoricalProtectedFieldMigrationResult from(HistoricalProtectedFieldMigrationCycleResult result) {
        List<HistoricalProtectedFieldMigrationFieldResult> fields = new ArrayList<>();
        for (HistoricalProtectedFieldMigrationCycleResult.FieldResult field : result.getFieldResults()) {
            fields.add(new HistoricalProtectedFieldMigrationFieldResult(field.getOwnerType(), field.getFieldCode(),
                    field.getBatches(), field.getScanned(), field.getMigrated(), field.getSkippedConcurrentChange(),
                    field.getAlreadyHandled(), field.getAlreadyProtected(), field.getBlankNormalized(),
                    field.getNoMigrationRequired(), field.getIsolated(), field.isExhausted(), field.isFailed()));
        }
        String status = result.isLockAcquired()
                ? (result.getFailedFields() > 0 || result.getSkippedConcurrentChange() > 0 || result.getIsolated() > 0
                   ? "PARTIAL" : "COMPLETED")
                : "LOCK_BUSY";
        return new HistoricalProtectedFieldMigrationResult(status, result.isLockAcquired(), result.getScanned(),
                result.getMigrated(), result.getSkippedConcurrentChange(), result.getAlreadyHandled(),
                result.getAlreadyProtected(), result.getBlankNormalized(), result.getNoMigrationRequired(),
                result.getIsolated(), result.getFailedFields(), fields);
    }

    /**
     * 配置或迁移入口故障时的安全响应；异常类型和消息不允许进入接口。
     *
     * @return 处理结果
     */
    public static HistoricalProtectedFieldMigrationResult failed() {
        return new HistoricalProtectedFieldMigrationResult("FAILED", false, 0, 0, 0, 0, 0,
                Collections.emptyList());
    }

    /**
     * 获取状态。
     *
     * @return 字符串结果
     */
    public String getStatus() {
        return status;
    }

    /**
     * 判断LockAcquired。
     *
     * @return 是否成功
     */
    public boolean isLockAcquired() {
        return lockAcquired;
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
     * 获取失败字段。
     *
     * @return 受影响行数
     */
    public int getFailedFields() {
        return failedFields;
    }

    /**
     * 获取字段结果。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public List<HistoricalProtectedFieldMigrationFieldResult> getFieldResults() {
        return fieldResults;
    }
}
