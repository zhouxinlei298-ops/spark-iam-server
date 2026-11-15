package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 保护批量任务字段进度视图。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
@Getter
@Setter
@Accessors(chain = true)
public class ProtectionTaskFieldVO {

    private String ownerType;
    private String fieldCode;
    private String dataState;
    private Long totalCount;
    private Long processedCount;
    private Long successCount;
    private Long failureCount;
    private Long isolationCount;
    private String failureReasonCode;
    private Long cursorRecordId;
    private Boolean completed;
    private Integer version;
}
