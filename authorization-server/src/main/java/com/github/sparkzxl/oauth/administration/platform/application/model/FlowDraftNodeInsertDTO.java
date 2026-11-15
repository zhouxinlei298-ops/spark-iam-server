package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Data;

/**
 * <p>
 * 向草稿任务清单中插入一个新任务。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-06 14:00:00
 */
@Data
public class FlowDraftNodeInsertDTO {
    private String taskId;
    private String requirement;
    private String conditionEvaluatorId;
    private Integer lockVersion;
}
