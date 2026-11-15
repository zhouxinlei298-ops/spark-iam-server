package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 业务读取可用的保护投影快照。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectedProjectionView {

    private final Long ownerId;
    private final String fieldCode;
    private final String maskedValue;
    private final String eqIdx;

    public ProtectedProjectionView(Long ownerId, String fieldCode, String maskedValue, String eqIdx) {
        this.ownerId = ownerId;
        this.fieldCode = fieldCode;
        this.maskedValue = maskedValue;
        this.eqIdx = eqIdx;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public String getFieldCode() {
        return fieldCode;
    }

    public String getMaskedValue() {
        return maskedValue;
    }

    public String getEqIdx() {
        return eqIdx;
    }
}
