package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftMutationPreview;
import com.github.sparkzxl.oauth.administration.platform.application.model.TaskCapabilities;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 分析草稿图节点删除与任务替换对现有结果边的影响。
 * </p>
 *
 * <p>存在受影响边时不允许直接持久化。调用方必须显式删除、终止或重新映射每条边；
 * 本类绝不将被删除节点的前驱自动连接到后继，也不会在替换任务后沿用不再被支持的 outcome。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
@Component
public class FlowDraftImpactAnalyzer {

    private final Set<String> systemNecessaryKeys;

    /**
     * FlowDraftImpactAnalyzer构造器。
     *
     */
    public FlowDraftImpactAnalyzer() {
        this.systemNecessaryKeys = Collections.emptySet();
    }

    /**
     * FlowDraftImpactAnalyzer构造器。
     *
     * @param systemNecessaryKeys systemNecessary键参数
     */
    public FlowDraftImpactAnalyzer(Set<String> systemNecessaryKeys) {
        this.systemNecessaryKeys = systemNecessaryKeys == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<String>(systemNecessaryKeys));
    }

    /**
     * 兼容入口：仅预检节点删除影响，不比较任务替换的 outcome 能力差异。
     *
     * @param existingExecutions 当前节点
     * @param existingEdges      当前边
     * @param proposedExecutions 拟保存节点
     * @return 脱敏影响预览
     */
    public FlowDraftMutationPreview preview(List<Map<String, Object>> existingExecutions,
                                            List<Map<String, Object>> existingEdges,
                                            List<Map<String, Object>> proposedExecutions) {
        return preview(existingExecutions, existingEdges, proposedExecutions,
                Collections.emptyList(), taskId -> null);
    }

    /**
     * 预检节点删除与任务替换对结果边的影响。
     *
     * <p>删除节点会列出受影响的入边和出边；替换任务会比较新任务声明的 outcome，
     * 把旧 outcome 不再被新任务支持的出边标记为需要重新映射。两种情形都禁止自动重连，
     * 调用方必须逐边显式删除、终止或重映射。</p>
     *
     * @param existingExecutions 当前节点
     * @param existingEdges      当前边（已转换为 flowNodeKey 引用）
     * @param proposedExecutions 拟保存节点
     * @param proposedEdges      拟保存边（flowNodeKey 引用，含 outcome）
     * @param outcomesByTask     taskId 到该任务声明 outcome 值集合的解析器；返回 null 表示无法确定（保守标记全部出边）
     * @return 脱敏影响预览
     */
    public FlowDraftMutationPreview preview(List<Map<String, Object>> existingExecutions,
                                            List<Map<String, Object>> existingEdges,
                                            List<Map<String, Object>> proposedExecutions,
                                            List<Map<String, Object>> proposedEdges,
                                            Function<String, Set<String>> outcomesByTask) {
        return previewCapabilities(existingExecutions, existingEdges, proposedExecutions, proposedEdges,
                adaptOutcomesResolver(outcomesByTask));
    }

    /**
     * 预检节点删除与任务替换对结果边的完整影响（outcome、交互、评估器维度）。
     *
     * <p>替换任务时比较旧/新任务的完整能力差异；删除节点时检查系统必要任务、条件网关和交互定义。</p>
     *
     * @param existingExecutions 当前节点
     * @param existingEdges      当前边（flowNodeKey 引用）
     * @param proposedExecutions 拟保存节点
     * @param proposedEdges      拟保存边（flowNodeKey 引用）
     * @param capabilitiesByTask taskId 到任务能力摘要的解析器
     * @return 影响预览
     */
    public FlowDraftMutationPreview previewCapabilities(List<Map<String, Object>> existingExecutions,
                                                        List<Map<String, Object>> existingEdges,
                                                        List<Map<String, Object>> proposedExecutions,
                                                        List<Map<String, Object>> proposedEdges,
                                                        Function<String, TaskCapabilities> capabilitiesByTask) {
        Map<String, String> existingTaskByKey = taskByKey(existingExecutions);
        Map<String, String> proposedTaskByKey = taskByKey(proposedExecutions);
        Set<String> proposedKeys = proposedTaskByKey.keySet();

        // 1. 被删除的节点
        List<String> removed = new ArrayList<String>();
        for (String key : existingTaskByKey.keySet()) {
            if (!proposedKeys.contains(key)) {
                removed.add(key);
            }
        }
        Set<String> removedSet = new HashSet<String>(removed);

        // 2. 被替换的节点
        List<String> replaced = new ArrayList<String>();
        for (String key : proposedKeys) {
            String oldTask = existingTaskByKey.get(key);
            String newTask = proposedTaskByKey.get(key);
            if (oldTask != null && newTask != null && !oldTask.equals(newTask)) {
                replaced.add(key);
            }
        }

        // 3. 删除影响：受影响入边与出边
        List<String> incoming = new ArrayList<String>();
        List<String> outgoing = new ArrayList<String>();
        for (Map<String, Object> edge : nullSafe(existingEdges)) {
            String source = text(edge.get("sourceFlowNodeKey"));
            String target = text(edge.get("targetFlowNodeKey"));
            String edgeKey = text(edge.get("edgeKey"));
            if (edgeKey == null) {
                edgeKey = text(edge.get("id"));
            }
            if (removedSet.contains(target)) {
                incoming.add(edgeKey);
            }
            if (removedSet.contains(source)) {
                outgoing.add(edgeKey);
            }
        }

        // 4. 系统必要任务检测
        List<String> systemBlocked = new ArrayList<String>();
        for (String key : removed) {
            if (systemNecessaryKeys.contains(key)) {
                systemBlocked.add(key);
            }
        }

        // 5. 删除节点的条件网关与交互影响标记
        boolean hasConditionGatewayImpact = false;
        boolean hasInteractionImpact = false;
        Map<String, Map<String, Object>> existingExecMap = executionMap(existingExecutions);
        for (String key : removed) {
            Map<String, Object> exec = existingExecMap.get(key);
            if (exec == null) {
                continue;
            }
            if (!hasConditionGatewayImpact && text(exec.get("conditionEvaluatorId")) != null) {
                hasConditionGatewayImpact = true;
            }
            if (!hasInteractionImpact && text(exec.get("interactionType")) != null) {
                hasInteractionImpact = true;
            }
        }

        // 6. 替换影响：outcome 失配边 + 交互/评估器能力差异
        List<String> mismatched = new ArrayList<String>();
        List<String> lostInteractions = new ArrayList<String>();
        List<String> lostEvaluators = new ArrayList<String>();
        for (String replacedKey : replaced) {
            String oldTaskId = existingTaskByKey.get(replacedKey);
            String newTaskId = proposedTaskByKey.get(replacedKey);
            TaskCapabilities oldCaps = capabilitiesByTask.apply(oldTaskId);
            TaskCapabilities newCaps = capabilitiesByTask.apply(newTaskId);
            Set<String> newOutcomes = newCaps == null ? null : newCaps.outcomes();
            for (Map<String, Object> edge : nullSafe(proposedEdges)) {
                if (!replacedKey.equals(text(edge.get("sourceFlowNodeKey")))) {
                    continue;
                }
                String outcome = text(edge.get("outcome"));
                if (outcome == null) {
                    continue;
                }
                boolean stillSupported = newOutcomes != null && newOutcomes.contains(outcome);
                if (!stillSupported) {
                    mismatched.add(edgeRef(edge, replacedKey, outcome));
                }
            }
            if (oldCaps != null && newCaps != null) {
                for (String interaction : oldCaps.interactionTypes()) {
                    if (!newCaps.interactionTypes().contains(interaction)) {
                        lostInteractions.add(interaction);
                    }
                }
                for (String evaluator : oldCaps.evaluatorIds()) {
                    if (!newCaps.evaluatorIds().contains(evaluator)) {
                        lostEvaluators.add(evaluator);
                    }
                }
            }
        }

        List<String> errors = new ArrayList<String>();
        if (!systemBlocked.isEmpty()) {
            errors.add("以下节点为系统必要任务，不允许删除：" + String.join("、", systemBlocked));
        }
        if (!incoming.isEmpty() || !outgoing.isEmpty()) {
            errors.add("删除节点会产生受影响边；请逐边选择删除、终止或重新映射，系统不会自动重连");
        }
        if (!mismatched.isEmpty()) {
            errors.add("替换任务后以下出边的 outcome 不再被新任务支持，请重新映射：" + String.join("、", mismatched));
        }

        FlowDraftMutationPreview result = new FlowDraftMutationPreview();
        result.setRemovedFlowNodeKeys(removed);
        result.setReplacedFlowNodeKeys(replaced);
        result.setOutcomeMismatchEdgeKeys(mismatched);
        result.setAffectedIncomingEdgeKeys(incoming);
        result.setAffectedOutgoingEdgeKeys(outgoing);
        result.setLostInteractionTypes(lostInteractions);
        result.setLostEvaluatorIds(lostEvaluators);
        result.setSystemNecessaryKeys(systemBlocked);
        result.setHasConditionGatewayImpact(hasConditionGatewayImpact);
        result.setHasInteractionImpact(hasInteractionImpact);
        result.setErrors(errors);
        result.setSafeToPersist(errors.isEmpty());
        return result;
    }

    private static Function<String, TaskCapabilities> adaptOutcomesResolver(
            final Function<String, Set<String>> outcomesByTask) {
        return new Function<String, TaskCapabilities>() {
            @Override
            public TaskCapabilities apply(String taskId) {
                Set<String> outcomes = outcomesByTask.apply(taskId);
                return outcomes == null ? null
                        : new TaskCapabilities(outcomes, Collections.emptySet(),
                        Collections.emptySet());
            }
        };
    }

    private static String edgeRef(Map<String, Object> edge, String sourceKey, String outcome) {
        String edgeKey = text(edge.get("edgeKey"));
        if (edgeKey != null) {
            return edgeKey;
        }
        String target = text(edge.get("targetFlowNodeKey"));
        return target != null ? sourceKey + "/" + outcome + "->" + target : sourceKey + "/" + outcome;
    }

    private static Map<String, String> taskByKey(List<Map<String, Object>> values) {
        Map<String, String> result = new LinkedHashMap<String, String>();
        if (values != null) {
            for (Map<String, Object> value : values) {
                String key = text(value.get("flowNodeKey"));
                if (key != null) {
                    result.put(key, text(value.get("taskId")));
                }
            }
        }
        return result;
    }

    private static List<Map<String, Object>> nullSafe(List<Map<String, Object>> values) {
        return values == null ? Collections.emptyList() : values;
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String result = String.valueOf(value).trim();
        return result.isEmpty() ? null : result;
    }

    private static Map<String, Map<String, Object>> executionMap(List<Map<String, Object>> values) {
        Map<String, Map<String, Object>> result = new LinkedHashMap<>();
        if (values != null) {
            for (Map<String, Object> value : values) {
                String key = text(value.get("flowNodeKey"));
                if (key != null) {
                    result.put(key, value);
                }
            }
        }
        return result;
    }
}
