package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * <p>
 * 草稿任务编排提交。
 * </p>
 *
 * <p>业务人员只提交任务选择、执行要求和条件；<b>提交顺序不参与编译</b>，
 * 执行顺序由任务声明的固定依赖（{@code FlowTaskDefaultPolicy}）与稳定 {@code taskId}
 * 兜底排序决定。结果边由服务端根据开发者声明的 {@code FlowRoutingPolicy} 编译生成，
 * 管理端不提交也不编辑边。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
@Data
public class FlowDraftGraphUpdateDTO {
    private String displayName;
    private String description;
    private Integer lockVersion;
    /**
     * 任务选择快照；提交顺序不参与编译，服务端按固定依赖重新排序。
     *
     * <p>每个元素至少包含 {@code flowNodeKey}、{@code taskId}、{@code requirement}
     * (REQUIRED/ALTERNATIVE/CONDITIONAL/OPTIONAL)，可选 {@code conditionEvaluatorId} 与 {@code config}。
     * 新节点的 {@code clientRef} 仅用于同次保存内引用，不作为稳定图键。</p>
     */
    private List<Map<String, Object>> executions;
    /**
     * 显式组定义快照（FlowGroup/SUBFLOW）。
     *
     * <p>每个元素至少包含 {@code groupKey}、{@code type}(GROUP/SUBFLOW)、
     * {@code requirement}(REQUIRED/ALTERNATIVE/CONDITIONAL)、有序 {@code memberFlowNodeKeys}
     * 与可选 {@code conditionEvaluatorId}。传 null 表示不修改既有组定义；
     * 传空列表表示清空组定义。</p>
     */
    private List<Map<String, Object>> groups;
}
