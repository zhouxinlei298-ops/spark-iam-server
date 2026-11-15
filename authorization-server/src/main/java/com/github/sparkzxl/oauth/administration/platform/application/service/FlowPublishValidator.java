package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.flow.ExecutionRequirement;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.graph.FlowOutcome;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import java.util.*;
import org.springframework.stereotype.Component;

/**
 * 发布前校验器。
 *
 * <p>校验 Task 存在性、条件求值器存在性、requirement 合法性、
 * 固定依赖拓扑和至少一条有效执行路径。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Component
public class FlowPublishValidator {

    private final FlowTaskRegistry taskRegistry;
    private final FlowTypeBlueprintRegistry blueprintRegistry;

    /**
     * 创建带 Blueprint 校验的发布校验器。
     *
     * @param taskRegistry      任务注册表
     * @param blueprintRegistry Blueprint 注册表，允许 {@code null}；非空时发布校验会拒绝未注册的 FlowType
     */
    public FlowPublishValidator(FlowTaskRegistry taskRegistry, FlowTypeBlueprintRegistry blueprintRegistry) {
        this.taskRegistry = taskRegistry;
        this.blueprintRegistry = blueprintRegistry;
    }

    /**
     * 校验 Execution 列表。
     *
     * @param executions Execution 列表
     * @return 校验结果
     */
    public ValidationResult validate(List<Map<String, Object>> executions) {
        return validate(null, executions);
    }

    /**
     * 校验指定 Flow 类型的 Execution 列表。
     *
     * @param flowType   Flow 类型
     * @param executions Execution 列表
     * @return 校验结果
     */
    public ValidationResult validate(String flowType, List<Map<String, Object>> executions) {
        return validate(flowType, executions, null);
    }

    /**
     * 校验指定 Flow 类型的执行步骤和显式结果边。
     * CONTINUE、RETRY、REDIRECT 必须指向当前草稿中的目标步骤；SHOW_PAGE 和
     * TERMINATE 允许没有步骤目标，查询层会为 SHOW_PAGE 显式物化浏览器页面节点。
     *
     * @param flowType   流程类型参数
     * @param executions 执行参数
     * @param edges      连线参数
     * @return 处理结果
     */
    public ValidationResult validate(String flowType, List<Map<String, Object>> executions,
                                     List<Map<String, Object>> edges) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (blueprintRegistry != null && !isBlank(flowType) && blueprintRegistry.find(flowType) == null) {
            errors.add("FlowType '" + flowType + "' 没有注册的 Blueprint，无法发布");
        }

        if (executions == null || executions.isEmpty()) {
            errors.add("Execution 列表不能为空");
            return new ValidationResult(false, errors, warnings);
        }

        boolean hasRequired = false;
        FlowType resolvedFlowType = resolveFlowType(flowType);

        for (int i = 0; i < executions.size(); i++) {
            Map<String, Object> exec = executions.get(i);
            String prefix = "步骤[" + i + "] ";

            String taskId = asString(exec.get("taskId"));
            if (isBlank(taskId)) {
                errors.add(prefix + "taskId 不能为空");
            } else if (taskRegistry.find(taskId) == null) {
                errors.add(prefix + "task '" + taskId + "' 未注册");
            } else if (resolvedFlowType != null && taskRegistry.tasks(resolvedFlowType).stream()
                    .noneMatch(task -> taskId.equals(task.id()))) {
                errors.add(prefix + "task '" + taskId + "' 不支持 FlowType '" + resolvedFlowType.value() + "'");
            }

            String requirement = asString(exec.get("requirement"));
            if (!isValidRequirement(requirement)) {
                errors.add(prefix + "requirement '" + requirement + "' 不合法");
            } else if ("REQUIRED".equals(requirement)) {
                hasRequired = true;
            }

            String conditionEvaluatorId = asString(exec.get("conditionEvaluatorId"));
            if ("CONDITIONAL".equals(requirement) && isBlank(conditionEvaluatorId)) {
                errors.add(prefix + "CONDITIONAL 步骤必须配置 conditionEvaluatorId");
            } else if (!isBlank(conditionEvaluatorId)
                    && taskRegistry.findConditionEvaluator(conditionEvaluatorId) == null) {
                errors.add(prefix + "condition evaluator '" + conditionEvaluatorId + "' 未注册");
            } else if (!isBlank(conditionEvaluatorId) && resolvedFlowType != null
                    && taskRegistry.conditionEvaluators(resolvedFlowType).stream()
                    .noneMatch(evaluator -> conditionEvaluatorId.equals(evaluator.id()))) {
                errors.add(prefix + "condition evaluator '" + conditionEvaluatorId
                        + "' 不支持 FlowType '" + resolvedFlowType.value() + "'");
            } else if (!isBlank(conditionEvaluatorId)) {
                FlowTask task = taskRegistry.find(taskId);
                if (task != null && !task.descriptor().evaluatorIds().contains(conditionEvaluatorId)) {
                    errors.add(prefix + "condition evaluator '" + conditionEvaluatorId
                            + "' 未被 task '" + taskId + "' 的 FlowTaskDescriptor 显式允许");
                }
            }
        }

        if (!hasRequired) {
            warnings.add("Flow 中没有 REQUIRED 步骤，所有步骤可能全部跳过");
        }

        errors.addAll(validateSystemRequiredTasks(flowType, executions));
        errors.addAll(validateEdges(executions, edges));
        if (!isSystemManagedTopology(edges)) {
            errors.addAll(validateExplicitTopology(executions, edges));
        }
        validateOutcomeCoverage(executions, edges, errors, warnings);

        return new ValidationResult(errors.isEmpty(), errors, warnings);
    }

    private List<String> validateEdges(List<Map<String, Object>> executions,
                                       List<Map<String, Object>> edges) {
        List<String> errors = new ArrayList<>();
        if (edges == null || edges.isEmpty()) {
            return errors;
        }

        Set<String> flowNodeKeys = new HashSet<>();
        Map<String, String> taskIdsByFlowNodeKey = new java.util.LinkedHashMap<>();
        if (executions != null) {
            for (Map<String, Object> execution : executions) {
                String key = asString(execution == null ? null : execution.get("flowNodeKey"));
                if (key != null && !key.isEmpty()) {
                    flowNodeKeys.add(key);
                    taskIdsByFlowNodeKey.put(key, asString(execution.get("taskId")));
                }
            }
        }

        Set<String> sourceOutcomes = new HashSet<>();
        for (int i = 0; i < edges.size(); i++) {
            Map<String, Object> edge = edges.get(i);
            String prefix = "结果边[" + i + "] ";
            if (edge == null) {
                errors.add(prefix + "不能为空");
                continue;
            }
            String sourceKey = asString(edge.get("sourceFlowNodeKey"));
            String targetKey = asString(edge.get("targetFlowNodeKey"));
            String outcome = asString(edge.get("outcome"));
            String routeDirective = asString(edge.get("routeDirective"));
            boolean systemManaged = Boolean.TRUE.equals(edge.get("systemManaged"));
            if ((sourceKey == null || !flowNodeKeys.contains(sourceKey)) && !systemManaged) {
                errors.add(prefix + "结果边源不存在");
            }
            if (!isValidOutcome(outcome)) {
                errors.add(prefix + "outcome '" + outcome + "' 不合法");
            } else if (sourceKey != null && taskIdsByFlowNodeKey.containsKey(sourceKey)) {
                FlowTask sourceTask = taskRegistry.find(taskIdsByFlowNodeKey.get(sourceKey));
                if (sourceTask != null && !sourceTask.descriptor().outcomes().contains(FlowOutcome.of(outcome))) {
                    errors.add(prefix + "outcome '" + outcome + "' 不被 task '"
                            + sourceTask.id() + "' 的 FlowTaskDescriptor 支持");
                }
            }
            if (requiresExecutionTarget(routeDirective)
                    && targetKey != null && !flowNodeKeys.contains(targetKey)) {
                errors.add(prefix + "结果边目标不存在");
            }
            if (sourceKey != null && isValidOutcome(outcome)
                    && !sourceOutcomes.add(sourceKey + "#" + outcome)) {
                errors.add(prefix + "同一源步骤的 outcome 不能重复");
            }
        }
        return errors;
    }

    /**
     * 系统编译拓扑包含不持久化为业务 Execution 的协议入口，因此不能套用旧的
     * 显式图入口校验。其完整性已经由 ManagedFlowTopologyCompiler 保证。
     */
    private static boolean isSystemManagedTopology(List<Map<String, Object>> edges) {
        if (edges == null || edges.isEmpty()) {
            return false;
        }
        for (Map<String, Object> edge : edges) {
            if (edge == null || !Boolean.TRUE.equals(edge.get("systemManaged"))) {
                return false;
            }
        }
        return true;
    }

    /**
     * 显式图的基础结构校验。
     *
     * <p>无 edge 的历史定义继续由线性兼容编译器处理；一旦存在 edge，入口、可达性与
     * 每个执行节点的显式出边必须完整，避免发布后引擎在某一节点找不到路由。</p>
     */
    private static List<String> validateExplicitTopology(List<Map<String, Object>> executions,
                                                         List<Map<String, Object>> edges) {
        List<String> errors = new ArrayList<>();
        if (edges == null || edges.isEmpty()) {
            return errors;
        }
        Set<String> flowNodeKeys = new HashSet<>();
        if (executions != null) {
            for (Map<String, Object> execution : executions) {
                String key = asString(execution == null ? null : execution.get("flowNodeKey"));
                if (key != null && !key.isEmpty()) flowNodeKeys.add(key);
            }
        }
        if (flowNodeKeys.isEmpty()) {
            return errors;
        }
        Map<String, List<String>> targetsBySource = new java.util.LinkedHashMap<>();
        Set<String> targets = new HashSet<>();
        for (Map<String, Object> edge : edges) {
            if (edge == null) continue;
            String source = asString(edge.get("sourceFlowNodeKey"));
            String target = asString(edge.get("targetFlowNodeKey"));
            if (source == null || !flowNodeKeys.contains(source)) continue;
            List<String> next = targetsBySource.get(source);
            if (next == null) {
                next = new ArrayList<>();
                targetsBySource.put(source, next);
            }
            if (target != null && flowNodeKeys.contains(target)) {
                next.add(target);
                targets.add(target);
            }
        }
        List<String> entries = new ArrayList<>();
        for (String key : flowNodeKeys) {
            if (!targets.contains(key)) entries.add(key);
            if (!targetsBySource.containsKey(key)) {
                errors.add("显式图节点 " + key + " 缺少结果边");
            }
        }
        if (entries.size() != 1) {
            errors.add("显式图必须恰好有一个入口，当前为 " + entries.size() + " 个");
        }
        // 即使入口数量不正确，仍从所有候选入口执行可达性检查，确保发布前能暴露孤立节点。
        Set<String> reachable = new HashSet<>();
        java.util.ArrayDeque<String> pending = new java.util.ArrayDeque<>();
        pending.addAll(entries);
        while (!pending.isEmpty()) {
            String current = pending.removeFirst();
            if (!reachable.add(current)) continue;
            List<String> next = targetsBySource.get(current);
            if (next != null) for (String target : next) pending.addLast(target);
        }
        for (String key : flowNodeKeys) {
            if (!reachable.contains(key)) {
                errors.add("显式图节点 " + key + " 不可从入口到达");
            }
        }
        return errors;
    }


    /**
     * 校验每个节点的声明 outcome 是否都有结果边覆盖。
     *
     * <p>SUCCESS 和自定义 outcome 会到达路由解析器，没有边或默认边会导致运行时
     * flow_transition_not_found；SKIPPED 对 CONDITIONAL 节点同样需要路由；
     * ERROR/Failure 由引擎直接返回，不需要结果边。</p>
     */
    private void validateOutcomeCoverage(List<Map<String, Object>> executions,
                                         List<Map<String, Object>> edges,
                                         List<String> errors, List<String> warnings) {
        if (edges == null || edges.isEmpty() || executions == null) {
            return;
        }
        java.util.Map<String, java.util.Set<String>> outcomesBySource = new java.util.LinkedHashMap<>();
        java.util.Set<String> sourcesWithDefault = new HashSet<>();
        for (Map<String, Object> edge : edges) {
            String sourceKey = asString(edge.get("sourceFlowNodeKey"));
            if (sourceKey == null) {
                continue;
            }
            if (Boolean.TRUE.equals(edge.get("defaultEdge"))) {
                sourcesWithDefault.add(sourceKey);
            }
            String outcome = asString(edge.get("outcome"));
            if (outcome != null) {
                java.util.Set<String> set = outcomesBySource.get(sourceKey);
                if (set == null) {
                    set = new HashSet<>();
                    outcomesBySource.put(sourceKey, set);
                }
                set.add(outcome);
            }
        }
        for (Map<String, Object> exec : executions) {
            String key = asString(exec.get("flowNodeKey"));
            String taskId = asString(exec.get("taskId"));
            String requirement = asString(exec.get("requirement"));
            if (key == null || taskId == null) {
                continue;
            }
            FlowTask task = taskRegistry.find(taskId);
            if (task == null) {
                continue;
            }
            java.util.Set<String> covered = outcomesBySource.getOrDefault(key, Collections.emptySet());
            boolean hasDefault = sourcesWithDefault.contains(key);
            for (FlowOutcome outcome : task.descriptor().outcomes()) {
                String outcomeStr = outcome.value();
                if ("ERROR".equals(outcomeStr)) {
                    continue;
                }
                if (covered.contains(outcomeStr) || hasDefault) {
                    continue;
                }
                if ("SKIPPED".equals(outcomeStr)) {
                    if ("CONDITIONAL".equals(requirement) || "ALTERNATIVE".equals(requirement)
                            || "OPTIONAL".equals(requirement)) {
                        warnings.add("步骤[" + key + "] (" + taskId
                                + ") 声明了 SKIPPED 但没有对应边，条件不满足时引擎无法路由");
                    }
                } else {
                    errors.add("步骤[" + key + "] (" + taskId + ") 声明的 outcome '"
                            + outcomeStr + "' 没有对应的结果边或默认边");
                }
            }
        }
    }

    /**
     * 校验 FlowTask 注册表声明的系统必要任务。
     *
     * @param flowType   Flow 类型
     * @param executions Execution 列表
     * @return 校验错误；为空表示通过
     */
    public List<String> validateSystemRequiredTasks(String flowType, List<Map<String, Object>> executions) {
        FlowType resolvedFlowType = resolveFlowType(flowType);
        if (resolvedFlowType == null) {
            return new ArrayList<>();
        }

        Map<String, String> requirementsByTaskId = new java.util.LinkedHashMap<>();
        if (executions != null) {
            for (Map<String, Object> execution : executions) {
                if (execution == null) {
                    continue;
                }
                String taskId = asString(execution.get("taskId"));
                if (taskId != null) {
                    requirementsByTaskId.put(taskId, asString(execution.get("requirement")));
                }
            }
        }

        List<String> errors = new ArrayList<>();
        for (FlowTask task : taskRegistry.requiredTasks(resolvedFlowType)) {
            String requirement = requirementsByTaskId.get(task.id());
            if (requirement == null) {
                errors.add(flowType + " Flow 缺少系统必要任务 '" + task.id() + "'");
            } else if (!ExecutionRequirement.REQUIRED.name().equals(requirement)) {
                errors.add(flowType + " Flow 的系统必要任务 '" + task.id() + "' 必须设置为 REQUIRED");
            }
        }
        return errors;
    }

    private static boolean isValidRequirement(String req) {
        return "REQUIRED".equals(req) || "CONDITIONAL".equals(req)
                || "ALTERNATIVE".equals(req) || "OPTIONAL".equals(req);
    }

    private static boolean isValidOutcome(String outcome) {
        try {
            FlowOutcome.of(outcome);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * 判断结果边是否必须指向一个已存在的执行节点。
     *
     * <p>原实现按已退役的 {@code action} 派生列判定；该列与 {@code route_directive} 一一对应
     * （{@code NEXT->NEXT}、{@code TERMINATE/PROTOCOL_FAILURE->TERMINATE}、历史等待恢复边
     * {@code ->WAIT}），因此改为直接读取 {@code route_directive}，行为等价且不再依赖镜像列。</p>
     */
    private static boolean requiresExecutionTarget(String routeDirective) {
        return "NEXT".equals(routeDirective);
    }

    private static FlowType resolveFlowType(String flowType) {
        if (isBlank(flowType)) {
            return null;
        }
        try {
            return FlowType.fromValue(flowType);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String asString(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static int toInt(Object o) {
        if (o == null) {
            return 0;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static Long toLong(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        try {
            return Long.valueOf(String.valueOf(o));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 校验结果。
     *
     * @author zhouxinlei
     * @since 2026-08-02
     */
    public static class ValidationResult {
        private final boolean valid;
        private final List<String> errors;
        private final List<String> warnings;

        /**
         * ValidationResult构造器。
         *
         * @param valid    valid参数
         * @param errors   错误参数
         * @param warnings warnings参数
         */
        public ValidationResult(boolean valid, List<String> errors, List<String> warnings) {
            this.valid = valid;
            this.errors = errors;
            this.warnings = warnings;
        }

        /**
         * 判断Valid。
         *
         * @return 是否成功
         */
        public boolean isValid() {
            return valid;
        }

        /**
         * 获取错误。
         *
         * @return 结果列表，无匹配记录时为空
         */
        public List<String> getErrors() {
            return errors;
        }

        /**
         * 获取Warnings。
         *
         * @return 结果列表，无匹配记录时为空
         */
        public List<String> getWarnings() {
            return warnings;
        }
    }
}
