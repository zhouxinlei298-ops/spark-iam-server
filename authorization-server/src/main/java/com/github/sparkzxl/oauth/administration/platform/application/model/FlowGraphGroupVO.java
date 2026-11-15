package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.List;
import lombok.Data;

/**
 * 图上的显式组定义投影。
 *
 * <p>只暴露组结构与组级条件，不含任务配置；成员顺序即执行顺序。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-13
 */
@Data
public class FlowGraphGroupVO {
    private String groupKey;
    /**
     * 组类型：GROUP/SUBFLOW。
     */
    private String type;
    /**
     * 组级执行要求：REQUIRED/ALTERNATIVE/CONDITIONAL。
     */
    private String requirement;
    private String conditionEvaluatorId;
    private String parentGroupKey;
    /**
     * 有序成员执行键。
     */
    private List<String> memberFlowNodeKeys;
}
