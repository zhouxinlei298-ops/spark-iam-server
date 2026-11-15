package com.github.sparkzxl.oauth.protection.application.model;

import java.time.LocalDateTime;

/**
 * 揭示审计脱敏记录。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectedFieldRevealAuditRecordView {

    private final Long id;
    private final String tenantId;
    private final String gatewayCaller;
    private final String requesterCaller;
    private final String ownerType;
    private final Integer ownerCount;
    private final String fieldCodes;
    private final String purpose;
    private final String reasonHash;
    private final String correlationId;
    private final String resultCode;
    private final String stage;
    private final LocalDateTime createdAt;

    public ProtectedFieldRevealAuditRecordView(Long id, String tenantId, String gatewayCaller,
                                               String requesterCaller, String ownerType, Integer ownerCount,
                                               String fieldCodes, String purpose, String reasonHash,
                                               String correlationId, String resultCode, String stage,
                                               LocalDateTime createdAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.gatewayCaller = gatewayCaller;
        this.requesterCaller = requesterCaller;
        this.ownerType = ownerType;
        this.ownerCount = ownerCount;
        this.fieldCodes = fieldCodes;
        this.purpose = purpose;
        this.reasonHash = reasonHash;
        this.correlationId = correlationId;
        this.resultCode = resultCode;
        this.stage = stage;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getGatewayCaller() {
        return gatewayCaller;
    }

    public String getRequesterCaller() {
        return requesterCaller;
    }

    public String getOwnerType() {
        return ownerType;
    }

    public Integer getOwnerCount() {
        return ownerCount;
    }

    public String getFieldCodes() {
        return fieldCodes;
    }

    public String getPurpose() {
        return purpose;
    }

    public String getReasonHash() {
        return reasonHash;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getResultCode() {
        return resultCode;
    }

    public String getStage() {
        return stage;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
