package org.apollo.oauth.administration.protection.application.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 历史受保护字段迁移调度周期结果。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class HistoricalProtectedFieldMigrationCycleResult {
    private final boolean lockAcquired;
    private final List<FieldResult> fieldResults;

    /**
     * HistoricalProtectedFieldMigrationCycleResult构造器。
     *
     * @param lockAcquired lockAcquired参数
     * @param fieldResults 字段结果参数
     */
    public HistoricalProtectedFieldMigrationCycleResult(boolean lockAcquired, List<FieldResult> fieldResults) {
        if (fieldResults == null) {
            throw new IllegalArgumentException("historical migration field results are required");
        }
        this.lockAcquired = lockAcquired;
        this.fieldResults = Collections.unmodifiableList(new ArrayList<>(fieldResults));
    }

    /**
     * 锁占用中。
     *
     * @return 处理结果
     */
    public static HistoricalProtectedFieldMigrationCycleResult lockBusy() {
        return new HistoricalProtectedFieldMigrationCycleResult(false, Collections.emptyList());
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
     * 获取字段结果。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public List<FieldResult> getFieldResults() {
        return fieldResults;
    }

    /**
     * 获取Scanned。
     *
     * @return 受影响行数
     */
    public int getScanned() {
        int total = 0;
        for (FieldResult result : fieldResults) {
            total += result.getScanned();
        }
        return total;
    }

    /**
     * 获取Migrated。
     *
     * @return 受影响行数
     */
    public int getMigrated() {
        int total = 0;
        for (FieldResult result : fieldResults) {
            total += result.getMigrated();
        }
        return total;
    }

    /**
     * 获取SkippedConcurrent变更。
     *
     * @return 受影响行数
     */
    public int getSkippedConcurrentChange() {
        int total = 0;
        for (FieldResult result : fieldResults) {
            total += result.getSkippedConcurrentChange();
        }
        return total;
    }

    /**
     * 获取AlreadyHandled。
     *
     * @return 受影响行数
     */
    public int getAlreadyHandled() {
        int total = 0;
        for (FieldResult result : fieldResults) {
            total += result.getAlreadyHandled();
        }
        return total;
    }

    /**
     * 获取Already保护。
     *
     * @return 受影响行数
     */
    public int getAlreadyProtected() {
        int total = 0;
        for (FieldResult result : fieldResults) {
            total += result.getAlreadyProtected();
        }
        return total;
    }

    /**
     * 获取BlankNormalized。
     *
     * @return 受影响行数
     */
    public int getBlankNormalized() {
        int total = 0;
        for (FieldResult result : fieldResults) {
            total += result.getBlankNormalized();
        }
        return total;
    }

    /**
     * 获取No迁移必填。
     *
     * @return 受影响行数
     */
    public int getNoMigrationRequired() {
        int total = 0;
        for (FieldResult result : fieldResults) {
            total += result.getNoMigrationRequired();
        }
        return total;
    }

    /**
     * 获取Isolated。
     *
     * @return 受影响行数
     */
    public int getIsolated() {
        int total = 0;
        for (FieldResult result : fieldResults) {
            total += result.getIsolated();
        }
        return total;
    }

    /**
     * 获取失败字段。
     *
     * @return 受影响行数
     */
    public int getFailedFields() {
        int total = 0;
        for (FieldResult result : fieldResults) {
            if (result.isFailed()) {
                total++;
            }
        }
        return total;
    }

    /**
     * 获取失败字段键。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public List<String> getFailedFieldKeys() {
        List<String> keys = new ArrayList<>();
        for (FieldResult result : fieldResults) {
            if (result.isFailed()) {
                keys.add(result.getOwnerType() + ':' + result.getFieldCode());
            }
        }
        return Collections.unmodifiableList(keys);
    }

    /**
     * 字段结果。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    public static final class FieldResult {
        private final String ownerType;
        private final String fieldCode;
        private final int batches;
        private final int scanned;
        private final int migrated;
        private final int skippedConcurrentChange;
        private final int alreadyHandled;
        private final int alreadyProtected;
        private final int blankNormalized;
        private final int noMigrationRequired;
        private final int isolated;
        private final boolean exhausted;
        private final boolean failed;

        /**
         * FieldResult构造器。
         *
         * @param ownerType               所有者类型参数
         * @param fieldCode               字段编码参数
         * @param batches                 batches参数
         * @param scanned                 scanned参数
         * @param migrated                migrated参数
         * @param skippedConcurrentChange skippedConcurrent变更参数
         * @param isolated                isolated参数
         * @param exhausted               exhausted参数
         * @param failed                  失败参数
         */
        public FieldResult(String ownerType, String fieldCode, int batches, int scanned, int migrated,
                           int skippedConcurrentChange, int isolated, boolean exhausted, boolean failed) {
            this(ownerType, fieldCode, batches, scanned, migrated, skippedConcurrentChange, 0, isolated,
                    exhausted, failed);
        }

        /**
         * FieldResult构造器。
         *
         * @param ownerType               所有者类型参数
         * @param fieldCode               字段编码参数
         * @param batches                 batches参数
         * @param scanned                 scanned参数
         * @param migrated                migrated参数
         * @param skippedConcurrentChange skippedConcurrent变更参数
         * @param alreadyHandled          alreadyHandled参数
         * @param isolated                isolated参数
         * @param exhausted               exhausted参数
         * @param failed                  失败参数
         */
        public FieldResult(String ownerType, String fieldCode, int batches, int scanned, int migrated,
                           int skippedConcurrentChange, int alreadyHandled, int isolated, boolean exhausted, boolean failed) {
            this(ownerType, fieldCode, batches, scanned, migrated, skippedConcurrentChange, alreadyHandled,
                    alreadyHandled, 0, 0, isolated, exhausted, failed);
        }

        /**
         * FieldResult构造器。
         *
         * @param ownerType               所有者类型参数
         * @param fieldCode               字段编码参数
         * @param batches                 batches参数
         * @param scanned                 scanned参数
         * @param migrated                migrated参数
         * @param skippedConcurrentChange skippedConcurrent变更参数
         * @param alreadyHandled          alreadyHandled参数
         * @param alreadyProtected        already保护参数
         * @param blankNormalized         blankNormalized参数
         * @param noMigrationRequired     no迁移必填参数
         * @param isolated                isolated参数
         * @param exhausted               exhausted参数
         * @param failed                  失败参数
         */
        public FieldResult(String ownerType, String fieldCode, int batches, int scanned, int migrated,
                           int skippedConcurrentChange, int alreadyHandled, int alreadyProtected, int blankNormalized,
                           int noMigrationRequired, int isolated, boolean exhausted, boolean failed) {
            if (ownerType == null || fieldCode == null || batches < 0 || scanned < 0 || migrated < 0
                    || skippedConcurrentChange < 0 || alreadyHandled < 0 || isolated < 0
                    || alreadyProtected < 0 || blankNormalized < 0 || noMigrationRequired < 0
                    || alreadyHandled != alreadyProtected + blankNormalized + noMigrationRequired
                    || migrated + skippedConcurrentChange + alreadyHandled + isolated > scanned) {
                throw new IllegalArgumentException("invalid historical migration field result");
            }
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
}
