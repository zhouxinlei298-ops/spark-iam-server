package com.github.sparkzxl.oauth.protection.application.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * adapter 边界内的批量解密请求。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectedRevealRequest {

    private final String applicationId;
    private final String entityName;
    private final String fieldName;
    private final String purpose;
    private final String reason;
    private final String outputMode;
    private final List<ProtectedRevealItemCommand> items;

    public ProtectedRevealRequest(String applicationId, String entityName, String fieldName, String purpose,
                                  String reason, String outputMode, List<ProtectedRevealItemCommand> items) {
        this.applicationId = applicationId;
        this.entityName = entityName;
        this.fieldName = fieldName;
        this.purpose = purpose;
        this.reason = reason;
        this.outputMode = outputMode;
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
    }

    public String getApplicationId() {
        return applicationId;
    }

    public String getEntityName() {
        return entityName;
    }

    public String getFieldName() {
        return fieldName;
    }

    public String getPurpose() {
        return purpose;
    }

    public String getReason() {
        return reason;
    }

    public String getOutputMode() {
        return outputMode;
    }

    public List<ProtectedRevealItemCommand> getItems() {
        return items;
    }
}
