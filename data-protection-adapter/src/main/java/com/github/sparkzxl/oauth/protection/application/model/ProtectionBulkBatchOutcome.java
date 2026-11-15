package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 单个批次的转换结果事实。
 *
 * <p>只保存计数、游标和原因码，不保存明文、密文、掩码或异常堆栈。出现阻塞事实（失败或隔离）时，
 * 游标停在最后一条成功记录上，后续批次和跨实例恢复都必须从该游标继续，不得跳过异常记录。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public class ProtectionBulkBatchOutcome {

    private final int processed;
    private final int success;
    private final int failure;
    private final int isolation;
    private final long nextCursorRecordId;
    private final String failureReasonCode;

    /**
     * 创建批次结果。
     *
     * @param processed         已处理记录数
     * @param success           成功记录数
     * @param failure           失败记录数
     * @param isolation         隔离记录数
     * @param nextCursorRecordId 下一批次游标
     * @param failureReasonCode 首个阻塞原因码，无阻塞时为空
     */
    public ProtectionBulkBatchOutcome(int processed, int success, int failure, int isolation,
                                      long nextCursorRecordId, String failureReasonCode) {
        if (processed < 0 || success < 0 || failure < 0 || isolation < 0 || nextCursorRecordId < 0L) {
            throw new IllegalArgumentException("protection bulk batch outcome is invalid");
        }
        this.processed = processed;
        this.success = success;
        this.failure = failure;
        this.isolation = isolation;
        this.nextCursorRecordId = nextCursorRecordId;
        this.failureReasonCode = failureReasonCode;
    }

    public int getProcessed() {
        return processed;
    }

    public int getSuccess() {
        return success;
    }

    public int getFailure() {
        return failure;
    }

    public int getIsolation() {
        return isolation;
    }

    public long getNextCursorRecordId() {
        return nextCursorRecordId;
    }

    public String getFailureReasonCode() {
        return failureReasonCode;
    }

    /**
     * 判断批次是否存在阻塞事实。
     *
     * @return 存在失败或隔离时返回 true
     */
    public boolean blocking() {
        return failure > 0 || isolation > 0;
    }
}
