package com.github.sparkzxl.oauth.protection.application.model;

import java.time.LocalDateTime;

/**
 * 揭示审计分页查询条件。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectedFieldRevealAuditPageQuery {

    private final String tenantId;
    private final long current;
    private final long size;
    private final String gatewayCaller;
    private final String requesterCaller;
    private final String ownerType;
    private final String fieldCode;
    private final String purpose;
    private final String resultCode;
    private final String stage;
    private final String correlationId;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;

    public ProtectedFieldRevealAuditPageQuery(String tenantId, long current, long size, String gatewayCaller,
                                              String requesterCaller, String ownerType, String fieldCode,
                                              String purpose, String resultCode, String stage, String correlationId,
                                              LocalDateTime startTime, LocalDateTime endTime) {
        this.tenantId = tenantId;
        this.current = current;
        this.size = size;
        this.gatewayCaller = gatewayCaller;
        this.requesterCaller = requesterCaller;
        this.ownerType = ownerType;
        this.fieldCode = fieldCode;
        this.purpose = purpose;
        this.resultCode = resultCode;
        this.stage = stage;
        this.correlationId = correlationId;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public String getTenantId() {
        return tenantId;
    }

    public long getCurrent() {
        return current;
    }

    public long getSize() {
        return size;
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

    public String getFieldCode() {
        return fieldCode;
    }

    public String getPurpose() {
        return purpose;
    }

    public String getResultCode() {
        return resultCode;
    }

    public String getStage() {
        return stage;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }
}
