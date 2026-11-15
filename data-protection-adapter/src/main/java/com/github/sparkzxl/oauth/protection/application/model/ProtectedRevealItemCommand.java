package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 明文揭示批次内的一条业务密文。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectedRevealItemCommand {

    private final String recordId;
    private final String ciphertext;
    private final String idempotencyKey;

    public ProtectedRevealItemCommand(String recordId, String ciphertext, String idempotencyKey) {
        this.recordId = recordId;
        this.ciphertext = ciphertext;
        this.idempotencyKey = idempotencyKey;
    }

    public String getRecordId() {
        return recordId;
    }

    public String getCiphertext() {
        return ciphertext;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}
