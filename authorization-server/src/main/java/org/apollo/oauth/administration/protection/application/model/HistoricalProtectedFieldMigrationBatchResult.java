package org.apollo.oauth.administration.protection.application.model;

/**
 * <p>
 * 历史受保护字段迁移批次结果
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
public final class HistoricalProtectedFieldMigrationBatchResult {

    private final int scanned;
    private final int migrated;
    private final int skippedConcurrentChange;
    private final int alreadyHandled;
    private final int alreadyProtected;
    private final int blankNormalized;
    private final int noMigrationRequired;
    private final int isolated;
    private final boolean exhausted;

    /**
     * 创建迁移批次结果
     *
     * @param scanned                 已扫描记录数
     * @param migrated                已迁移记录数
     * @param skippedConcurrentChange 因并发变更跳过的记录数
     * @param exhausted               是否已处理完成
     * @throws IllegalArgumentException 统计数据不合法时抛出
     */
    public HistoricalProtectedFieldMigrationBatchResult(int scanned, int migrated, int skippedConcurrentChange,
                                                        boolean exhausted) {
        this(scanned, migrated, skippedConcurrentChange, 0, 0, exhausted);
    }

    /**
     * 创建包含隔离数量的迁移批次结果。
     *
     * <p>隔离记录不包含明文、密文、掩码或索引；对组织动态属性而言，attributeFieldCode 的扫描位置
     * 仍由 protectionFieldCode 检查点管理。出现隔离时不能视为字段迁移成功，后续需在受控事务外完成
     * 盘点和修复，避免未知来源被并发任务重写。</p>
     *
     * @param scanned                 已扫描记录数
     * @param migrated                已迁移或已补建投影的记录数
     * @param skippedConcurrentChange 因并发更新跳过的记录数
     * @param isolated                无法安全判定来源而隔离的记录数
     * @param exhausted               是否已扫描到当前批次末尾
     */
    public HistoricalProtectedFieldMigrationBatchResult(int scanned, int migrated, int skippedConcurrentChange,
                                                        int isolated, boolean exhausted) {
        this(scanned, migrated, skippedConcurrentChange, 0, isolated, exhausted);
    }

    /**
     * 创建包含已处理、并发跳过和隔离数量的迁移批次结果。
     *
     * @param scanned                 已扫描记录数
     * @param migrated                已完成保护迁移记录数
     * @param skippedConcurrentChange 因并发更新跳过的记录数
     * @param alreadyHandled          已有完整保护结果或已无需迁移的记录数
     * @param isolated                无法安全处理而隔离的记录数
     * @param exhausted               是否已扫描到当前批次末尾
     */
    public HistoricalProtectedFieldMigrationBatchResult(int scanned, int migrated, int skippedConcurrentChange,
                                                        int alreadyHandled, int isolated, boolean exhausted) {
        this(scanned, migrated, skippedConcurrentChange, alreadyHandled, 0, 0, isolated, exhausted);
    }

    /**
     * 创建区分已处理原因的迁移批次结果。
     *
     * @param scanned                 已扫描记录数
     * @param migrated                已完成保护迁移记录数
     * @param skippedConcurrentChange 因并发更新跳过的记录数
     * @param alreadyProtected        已有完整 ADP 保护结果的记录数
     * @param blankNormalized         空字符串已清理为 NULL 的记录数
     * @param noMigrationRequired     原值为 NULL 且无需迁移的记录数
     * @param isolated                无法安全处理而隔离的记录数
     * @param exhausted               是否已扫描到当前批次末尾
     */
    public HistoricalProtectedFieldMigrationBatchResult(int scanned, int migrated, int skippedConcurrentChange,
                                                        int alreadyProtected, int blankNormalized,
                                                        int noMigrationRequired, int isolated, boolean exhausted) {
        int alreadyHandled = alreadyProtected + blankNormalized + noMigrationRequired;
        if (scanned < 0 || migrated < 0 || skippedConcurrentChange < 0 || isolated < 0
                || alreadyProtected < 0 || blankNormalized < 0 || noMigrationRequired < 0
                || migrated + skippedConcurrentChange + alreadyHandled + isolated > scanned) {
            throw new IllegalArgumentException("invalid historical migration batch result");
        }
        this.scanned = scanned;
        this.migrated = migrated;
        this.skippedConcurrentChange = skippedConcurrentChange;
        this.alreadyHandled = alreadyHandled;
        this.alreadyProtected = alreadyProtected;
        this.blankNormalized = blankNormalized;
        this.noMigrationRequired = noMigrationRequired;
        this.isolated = isolated;
        this.exhausted = exhausted;
    }

    /**
     * 获取扫描记录数
     *
     * @return 扫描记录数
     */
    public int getScanned() {
        return scanned;
    }

    /**
     * 获取迁移记录数
     *
     * @return 迁移记录数
     */
    public int getMigrated() {
        return migrated;
    }

    /**
     * 获取并发变更跳过记录数
     *
     * @return 并发变更跳过记录数
     */
    public int getSkippedConcurrentChange() {
        return skippedConcurrentChange;
    }

    /**
     * 获取已处理或无需迁移记录数。
     *
     * @return 已处理记录数
     */
    public int getAlreadyHandled() {
        return alreadyHandled;
    }

    /**
     * 获取已有完整 ADP 保护结果的记录数。
     *
     * @return 已有保护记录数
     */
    public int getAlreadyProtected() {
        return alreadyProtected;
    }

    /**
     * 获取空字符串已清理为 NULL 的记录数。
     *
     * @return 空值清理记录数
     */
    public int getBlankNormalized() {
        return blankNormalized;
    }

    /**
     * 获取原值为 NULL 且无需迁移的记录数。
     *
     * @return 无需迁移记录数
     */
    public int getNoMigrationRequired() {
        return noMigrationRequired;
    }

    /**
     * 获取因未知来源或受控解密失败而隔离的行数。
     *
     * @return 未计入成功迁移的隔离行数
     */
    public int getIsolated() {
        return isolated;
    }

    /**
     * 判断字段是否已迁移完成
     *
     * @return 是否已迁移完成
     */
    public boolean isExhausted() {
        return exhausted;
    }
}
