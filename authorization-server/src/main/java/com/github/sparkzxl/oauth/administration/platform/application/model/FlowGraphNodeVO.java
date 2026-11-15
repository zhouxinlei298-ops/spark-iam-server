package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.List;
import lombok.Data;

/**
 * 图节点仅携带可安全展示的任务元数据，不包含任务配置。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@Data
public class FlowGraphNodeVO {
    private String id;
    private String kind;
    private String taskId;
    private String flowNodeKey;
    private String label;
    /**
     * 稳定泳道标识；展示名称变更不会改变布局归属。
     */
    private String actorId;
    private Boolean configurable;
    private String conditionEvaluatorId;
    private String requirement;
    /**
     * 所属显式组键；不属于任何组时为 null。
     */
    private String groupKey;
    /**
     * 任务声明的交互类型（如 mfa_required、consent_required）；无交互时为 null。
     */
    private String interactionType;
    /**
     * 任务 Descriptor 声明的合法 outcome 值列表，供前端展示和草稿校验。
     */
    private List<String> declaredOutcomes;
    /**
     * 任务 Descriptor 声明的合法评估器标识列表。
     */
    private List<String> declaredEvaluatorIds;

    /**
     * 任务 Descriptor 声明的结果路由元数据，供简化视图展示。
     */
    private List<FlowGraphNodeRoutingVO> declaredRouting;

    /**
     * 设置ActorID。
     *
     * @param actorId actorID
     */
    public void setActorId(String actorId) {
        this.actorId = actorId == null ? null : actorId.trim().toUpperCase(java.util.Locale.ROOT);
    }

}
