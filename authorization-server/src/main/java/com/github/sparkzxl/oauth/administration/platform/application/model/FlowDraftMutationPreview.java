package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.List;
import lombok.Data;

/**
 * <p>
 * 草稿图变更的安全影响预览。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
@Data
public class FlowDraftMutationPreview {
    private boolean safeToPersist;
    private List<String> removedFlowNodeKeys;
    private List<String> replacedFlowNodeKeys;
    private List<String> outcomeMismatchEdgeKeys;
    private List<String> affectedIncomingEdgeKeys;
    private List<String> affectedOutgoingEdgeKeys;
    private List<String> errors;
    /**
     * 替换任务后不再被支持的交互类型。
     */
    private List<String> lostInteractionTypes;
    /**
     * 替换任务后不再被支持的条件评估器标识。
     */
    private List<String> lostEvaluatorIds;
    /**
     * 系统必要任务标识，不允许删除。
     */
    private List<String> systemNecessaryKeys;
    /**
     * 被删除的节点中包含条件网关评估器。
     */
    private boolean hasConditionGatewayImpact;
    /**
     * 被删除的节点中包含交互定义。
     */
    private boolean hasInteractionImpact;
}
