package com.github.sparkzxl.oauth.protection.application.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 揭示审计写入命令，只包含脱敏元数据。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectedFieldRevealAuditRecordCommand {

    private final String tenantId;
    private final String gatewayCaller;
    private final String requesterCaller;
    private final String ownerType;
    private final int ownerCount;
    private final List<String> fieldCodes;
    private final String purpose;
    private final String reasonHash;
    private final String correlationId;
    private final String stage;
    private final String resultCode;

    public ProtectedFieldRevealAuditRecordCommand(String tenantId, String gatewayCaller, String requesterCaller,
                                                  String ownerType, int ownerCount, List<String> fieldCodes,
                                                  String purpose, String reasonHash, String correlationId,
                                                  String stage, String resultCode) {
        this.tenantId = tenantId;
        this.gatewayCaller = gatewayCaller;
        this.requesterCaller = requesterCaller;
        this.ownerType = ownerType;
        this.ownerCount = ownerCount;
        this.fieldCodes = Collections.unmodifiableList(new ArrayList<>(fieldCodes));
        this.purpose = purpose;
        this.reasonHash = reasonHash;
        this.correlationId = correlationId;
        this.stage = stage;
        this.resultCode = resultCode;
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

    public int getOwnerCount() {
        return ownerCount;
    }

    public List<String> getFieldCodes() {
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

    public String getStage() {
        return stage;
    }

    public String getResultCode() {
        return resultCode;
    }
}
