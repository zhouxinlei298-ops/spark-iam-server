package com.github.sparkzxl.oauth.administration.platform.application.model;

import lombok.Data;

/**
 * <p>
 * 更新草稿任务的条件评估器。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-06 14:00:00
 */
@Data
public class FlowDraftConditionUpdateDTO {
    private String conditionEvaluatorId;
    private Integer lockVersion;
}
