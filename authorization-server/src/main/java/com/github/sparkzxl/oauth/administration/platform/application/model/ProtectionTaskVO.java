package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 保护批量任务视图。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
@Getter
@Setter
@Accessors(chain = true)
public class ProtectionTaskVO {

    private String taskId;
    private String operationType;
    private String operationDescription;
    private String scopeType;
    private String scopeId;
    private String status;
    private String statusDescription;
    private String ownerInstance;
    private Long totalCount;
    private Long successCount;
    private Long failureCount;
    private Long isolationCount;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private Integer version;
    private List<ProtectionTaskFieldVO> fields = new ArrayList<>();
}
