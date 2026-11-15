package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 明文揭示批次的单条结果。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectedRevealItemOutcome {

    private final String recordId;
    private final boolean success;
    private final String plaintext;
    private final String errorCode;

    public ProtectedRevealItemOutcome(String recordId, boolean success, String plaintext, String errorCode) {
        this.recordId = recordId;
        this.success = success;
        this.plaintext = plaintext;
        this.errorCode = errorCode;
    }

    public String getRecordId() {
        return recordId;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getPlaintext() {
        return plaintext;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
