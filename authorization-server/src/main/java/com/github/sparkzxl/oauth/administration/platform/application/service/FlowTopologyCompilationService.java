package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.flow.ExecutionRequirement;
import com.github.sparkzxl.iam.flow.FlowDefinition;
import com.github.sparkzxl.iam.flow.FlowExecution;
import com.github.sparkzxl.iam.flow.FlowGroup;
import com.github.sparkzxl.iam.flow.FlowGroupType;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.blueprint.FixedFlowStep;
import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprint;
import com.github.sparkzxl.iam.flow.graph.FlowEdge;
import com.github.sparkzxl.iam.flow.graph.FlowRouteDirective;
import com.github.sparkzxl.iam.flow.graph.FlowTaskDescriptor;
import com.github.sparkzxl.iam.flow.graph.FlowTaskRole;
import com.github.sparkzxl.iam.flow.graph.ManagedFlowTopologyDiagnostic;
import com.github.sparkzxl.iam.flow.graph.managed.ManagedFlowTopology;
import com.github.sparkzxl.iam.flow.graph.managed.ManagedFlowTopologyCompiler;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.flow.task.FlowTaskDefaultPolicy;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import com.github.sparkzxl.iam.flow.task.VirtualFlowNode;
import com.github.sparkzxl.iam.flow.validation.FlowTopologyValidator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 将 Blueprint 固定协议入口和任务声明的固定依赖编译为系统管理的 FlowEdge。
 * </p>
 *
 * <p>管理端只提交任务选择、执行要求和条件，不提交任务顺序或结果边。
 * 本组件负责将编排意图转换为运行所需的显式边，保证保存、发布、场景和图谱使用同一编译产物。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-06 14:00:00
 */
@Component
public class FlowTopologyCompilationService {

    private final FlowTypeBlueprintRegistry blueprintRegistry;
    private final FlowTaskRegistry taskRegistry;
    private final ManagedFlowTopologyCompiler compiler;
    private final FlowTopologyValidator groupTopologyValidator;

    /**
     * 创建编译服务。
     *
     * @param blueprintRegistry FlowType Blueprint 注册表
     * @param taskRegistry      已注册 FlowTask 注册表
     */
    public FlowTopologyCompilationService(FlowTypeBlueprintRegistry blueprintRegistry,
                                          FlowTaskRegistry taskRegistry) {
        this.blueprintRegistry = blueprintRegistry;
        this.taskRegistry = taskRegistry;
        this.compiler = new ManagedFlowTopologyCompiler();
        this.groupTopologyValidator = new FlowTopologyValidator(taskRegistry);
    }

    /**
     * 编译受控 Flow 拓扑。
     *
     * @param flowType          数据库存储的 FlowType 值
     * @param orderedExecutions 管理端提交的任务集合（不含协议入口；输入顺序不参与编译）
     * @return 含编译边和诊断的编译结果
     */
    public CompileResult compile(String flowType, List<Map<String, Object>> orderedExecutions) {
        return compile(flowType, orderedExecutions, Collections.<Map<String, Object>>emptyList());
    }

    /**
     * 编译受控 Flow 拓扑，并按框架组规则校验显式组定义。
     *
     * <p>宿主发布路径此前只跑 Blueprint 编译，没有复用框架 {@link FlowTopologyValidator}
     * 的组规则，导致「组成员缺失、同组任务重复、任务级与组级条件重复、ALTERNATIVE
     * 执行未归组」等问题要到运行期才暴露。这里在编译成功后追加同一份组校验诊断，
     * 使保存、发布与草稿校验共用框架语义。</p>
     *
     * @param flowType          数据库存储的 FlowType 值
     * @param orderedExecutions 管理端提交的任务集合（不含协议入口；输入顺序不参与编译）
     * @param groups            显式组定义快照；为空表示不校验组规则
     * @return 含编译边、组诊断与编译结果的编译结果
     */
    public CompileResult compile(String flowType, List<Map<String, Object>> orderedExecutions,
                                 List<Map<String, Object>> groups) {
        CompileResult result = compileTopology(flowType, orderedExecutions);
        if (!result.valid() || groups == null || groups.isEmpty()) {
            return result;
        }
        FlowDefinition definition = toFlowDefinition(flowType, orderedExecutions, result, groups);
        if (definition == null) {
            return result;
        }
        for (ManagedFlowTopologyDiagnostic diagnostic
                : groupTopologyValidator.validateGroupDefinitions(definition)) {
            result.diagnostics.add(diagnostic.message());
        }
        return result;
    }

    private CompileResult compileTopology(String flowType, List<Map<String, Object>> orderedExecutions) {
        FlowTypeBlueprint blueprint = blueprintRegistry.find(flowType);
        if (blueprint == null) {
            CompileResult result = new CompileResult();
            result.diagnostics.add("未注册 FlowType Blueprint: " + flowType);
            return result;
        }

        EndpointEntry endpointEntry = endpointEntryOf(blueprint);
        if (endpointEntry == null) {
            CompileResult result = new CompileResult();
            result.diagnostics.add("Blueprint 未声明 ENDPOINT_ENTRY 固定步骤: " + flowType);
            return result;
        }

        List<String> diagnostics = new ArrayList<String>();
        List<FlowExecution> businessExecutions = toFlowExecutions(orderedExecutions);
        businessExecutions = orderByTaskDependencies(flowType, businessExecutions, diagnostics);
        if (!diagnostics.isEmpty()) {
            return result(diagnostics);
        }
        Map<String, FlowTaskDescriptor> descriptors = buildDescriptors(endpointEntry, businessExecutions);

        ManagedFlowTopology topology = compiler.compile(endpointEntry.execution, businessExecutions, descriptors);
        CompileResult result = new CompileResult();
        result.edges = toEdgeMaps(topology.edges());
        for (FlowExecution execution : topology.executions()) {
            if (!endpointEntry.execution.flowNodeKey().equals(execution.flowNodeKey())) {
                result.orderedFlowNodeKeys.add(execution.flowNodeKey());
            }
        }
        for (ManagedFlowTopologyDiagnostic diagnostic : topology.diagnostics()) {
            result.diagnostics.add(diagnostic.message());
        }
        return result;
    }

    private List<FlowExecution> orderByTaskDependencies(String flowType, List<FlowExecution> executions,
                                                        List<String> diagnostics) {
        Map<String, FlowExecution> byNodeKey = new LinkedHashMap<String, FlowExecution>();
        Map<String, FlowTaskDefaultPolicy> policies =
                new LinkedHashMap<String, FlowTaskDefaultPolicy>();
        Map<String, List<String>> nodesByTaskId = new HashMap<String, List<String>>();
        FlowType type = FlowType.fromValue(flowType);
        for (FlowExecution execution : executions) {
            if (byNodeKey.put(execution.flowNodeKey(), execution) != null) {
                diagnostics.add("同一 Flow 执行节点键重复: " + execution.flowNodeKey());
                continue;
            }
            FlowTask task = taskRegistry.find(execution.taskId());
            if (task == null) {
                diagnostics.add("未注册任务: " + execution.taskId());
                continue;
            }
            FlowTaskDefaultPolicy policy = task.defaultPolicy(type);
            if (policy == null) {
                diagnostics.add("任务未声明固定默认位置: " + execution.taskId());
                continue;
            }
            policies.put(execution.flowNodeKey(), policy);
            List<String> nodes = nodesByTaskId.get(execution.taskId());
            if (nodes == null) {
                nodes = new ArrayList<String>();
                nodesByTaskId.put(execution.taskId(), nodes);
            }
            nodes.add(execution.flowNodeKey());
        }
        if (!diagnostics.isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, Integer> indegree = new HashMap<String, Integer>();
        Map<String, Set<String>> dependents = new HashMap<String, Set<String>>();
        for (String nodeKey : byNodeKey.keySet()) {
            indegree.put(nodeKey, 0);
        }
        for (Map.Entry<String, FlowTaskDefaultPolicy> entry : policies.entrySet()) {
            String nodeKey = entry.getKey();
            String taskId = byNodeKey.get(nodeKey).taskId();
            for (String predecessorTaskId : entry.getValue().runsAfterTaskIds()) {
                List<String> predecessors = nodesByTaskId.get(predecessorTaskId);
                if (predecessors == null || predecessors.isEmpty()) {
                    diagnostics.add("任务 '" + taskId + "' 缺少固定前置任务: " + predecessorTaskId);
                    continue;
                }
                for (String predecessor : predecessors) {
                    if (predecessor.equals(nodeKey)) {
                        continue;
                    }
                    indegree.put(nodeKey, indegree.get(nodeKey) + 1);
                    Set<String> values = dependents.get(predecessor);
                    if (values == null) {
                        values = new HashSet<String>();
                        dependents.put(predecessor, values);
                    }
                    values.add(nodeKey);
                }
            }
        }
        if (!diagnostics.isEmpty()) {
            return Collections.emptyList();
        }
        List<FlowExecution> result = new ArrayList<FlowExecution>();
        Set<String> emitted = new HashSet<String>();
        while (result.size() < executions.size()) {
            String next = null;
            for (String nodeKey : byNodeKey.keySet()) {
                if (emitted.contains(nodeKey) || indegree.get(nodeKey) != 0) {
                    continue;
                }
                if (next == null || compareByTaskThenKey(byNodeKey, nodeKey, next) < 0) {
                    next = nodeKey;
                }
            }
            if (next == null) {
                diagnostics.add("任务固定依赖存在循环");
                return Collections.emptyList();
            }
            emitted.add(next);
            result.add(byNodeKey.get(next));
            Set<String> values = dependents.get(next);
            if (values != null) {
                for (String dependent : values) {
                    indegree.put(dependent, indegree.get(dependent) - 1);
                }
            }
        }
        return result;
    }

    /**
     * 统一排序 tie-break：与框架 {@code DefaultFlowCompiler} 一致，按任务稳定标识
     * {@code taskId} 排序，同一任务多实例时再按 {@code flowNodeKey} 兜底。
     * 管理端新插入节点的 {@code flowNodeKey} 为 UUID，不能作为跨保存的稳定排序依据。
     */
    private static int compareByTaskThenKey(Map<String, FlowExecution> byNodeKey,
                                            String left, String right) {
        int byTask = byNodeKey.get(left).taskId().compareTo(byNodeKey.get(right).taskId());
        if (byTask != 0) {
            return byTask;
        }
        return left.compareTo(right);
    }

    private static CompileResult result(List<String> diagnostics) {
        CompileResult result = new CompileResult();
        result.diagnostics.addAll(diagnostics);
        return result;
    }

    private EndpointEntry endpointEntryOf(FlowTypeBlueprint blueprint) {
        FixedFlowStep entryStep = null;
        for (VirtualFlowNode node : blueprint.virtualNodes()) {
            if (!(node instanceof FixedFlowStep)) {
                continue;
            }
            FixedFlowStep step = (FixedFlowStep) node;
            if (step.taskRole() == FlowTaskRole.ENDPOINT_ENTRY) {
                entryStep = step;
                break;
            }
        }
        if (entryStep == null) {
            return null;
        }
        FlowExecution execution = new FlowExecution(entryStep.id(), entryStep.id(),
                ExecutionRequirement.REQUIRED, 0, null, null);
        FlowTaskDescriptor descriptor = entryStep.toDescriptor(blueprint.flowType());
        return new EndpointEntry(execution, descriptor);
    }

    private List<FlowExecution> toFlowExecutions(List<Map<String, Object>> executions) {
        if (executions == null || executions.isEmpty()) {
            return Collections.emptyList();
        }
        List<FlowExecution> result = new ArrayList<FlowExecution>(executions.size());
        for (Map<String, Object> exec : executions) {
            String flowNodeKey = str(exec.get("flowNodeKey"));
            String taskId = str(exec.get("taskId"));
            String requirementStr = str(exec.get("requirement"));
            ExecutionRequirement requirement = parseRequirement(requirementStr);
            String conditionEvaluatorId = str(exec.get("conditionEvaluatorId"));
            result.add(new FlowExecution(flowNodeKey, taskId, requirement, 0, conditionEvaluatorId, null));
        }
        return result;
    }

    private Map<String, FlowTaskDescriptor> buildDescriptors(EndpointEntry endpointEntry,
                                                             List<FlowExecution> businessExecutions) {
        Map<String, FlowTaskDescriptor> descriptors = new LinkedHashMap<String, FlowTaskDescriptor>();
        if (endpointEntry != null && endpointEntry.descriptor != null) {
            descriptors.put(endpointEntry.execution.taskId(), endpointEntry.descriptor);
        }
        for (FlowExecution exec : businessExecutions) {
            FlowTask task = taskRegistry.find(exec.taskId());
            if (task != null && task.descriptor() != null) {
                descriptors.put(task.id(), task.descriptor());
            }
        }
        return descriptors;
    }

    private List<Map<String, Object>> toEdgeMaps(List<FlowEdge> edges) {
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>(edges.size());
        for (FlowEdge edge : edges) {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            map.put("sourceFlowNodeKey", edge.sourceFlowNodeKey());
            map.put("targetFlowNodeKey", edge.targetFlowNodeKey());
            map.put("outcome", edge.outcome() != null ? edge.outcome().value() : null);
            map.put("routeDirective", edge.routeDirective() != null ? edge.routeDirective().name() : null);
            map.put("systemManaged", Boolean.TRUE);
            String outcomeVal = edge.outcome() != null ? edge.outcome().value() : "";
            map.put("label", directiveLabel(edge.routeDirective(), outcomeVal));
            result.add(map);
        }
        return result;
    }

    private static String directiveLabel(FlowRouteDirective directive, String outcome) {
        if (directive == null) return "成功后继续";
        switch (directive) {
            case NEXT:
                return "成功后继续";
            case TERMINATE:
                return "结束（" + outcome + "）";
            case PROTOCOL_FAILURE:
                return "协议失败结束（" + outcome + "）";
            default:
                return "成功后继续";
        }
    }

    private static ExecutionRequirement parseRequirement(String value) {
        if (value == null || value.trim().isEmpty()) {
            return ExecutionRequirement.REQUIRED;
        }
        try {
            return ExecutionRequirement.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return ExecutionRequirement.REQUIRED;
        }
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    /**
     * 把编译结果还原为框架 FlowDefinition，供组规则校验复用。
     *
     * <p>只用于校验：节点、边与组全部来自本次编译产物，不写入任何存储。</p>
     *
     * @param flowType          Flow 类型
     * @param orderedExecutions 管理端提交的执行节点
     * @param result            已成功的编译结果
     * @param groups            组定义快照
     * @return 校验用 FlowDefinition；缺少节点或边时返回 null
     */
    private FlowDefinition toFlowDefinition(String flowType, List<Map<String, Object>> orderedExecutions,
                                            CompileResult result, List<Map<String, Object>> groups) {
        List<FlowExecution> executions = toFlowExecutions(orderedExecutions);
        if (executions.isEmpty() || result.edges == null || result.edges.isEmpty()) {
            return null;
        }
        List<FlowEdge> edges = toFlowEdges(result.edges);
        List<FlowGroup> flowGroups = toFlowGroups(groups);
        if (edges.isEmpty() || flowGroups.isEmpty()) {
            return null;
        }
        return new FlowDefinition(str(orderedExecutions.get(0).get("flowKey")) == null
                ? flowType : str(orderedExecutions.get(0).get("flowKey")),
                FlowType.fromValue(flowType), null, null, true, executions, edges, flowGroups);
    }

    private static List<FlowEdge> toFlowEdges(List<Map<String, Object>> edgeMaps) {
        List<FlowEdge> edges = new ArrayList<FlowEdge>(edgeMaps.size());
        for (Map<String, Object> map : edgeMaps) {
            String outcome = str(map.get("outcome"));
            String directive = str(map.get("routeDirective"));
            String source = str(map.get("sourceFlowNodeKey"));
            String target = str(map.get("targetFlowNodeKey"));
            // 宿主编译产物不声明 edgeKey；这里派生稳定键，保证同一 (源, 结果) 只有一条边。
            String edgeKey = str(map.get("edgeKey"));
            if (edgeKey == null || edgeKey.trim().isEmpty()) {
                edgeKey = source + "|" + outcome + "|" + target;
            }
            edges.add(new FlowEdge(edgeKey,
                    source,
                    outcome == null ? null : com.github.sparkzxl.iam.flow.graph.FlowOutcome.of(outcome),
                    target,
                    Boolean.TRUE.equals(map.get("defaultEdge")),
                    directive == null ? null
                            : FlowRouteDirective.valueOf(directive.trim().toUpperCase(java.util.Locale.ROOT))));
        }
        return edges;
    }

    private static List<FlowGroup> toFlowGroups(List<Map<String, Object>> groupMaps) {
        List<FlowGroup> groups = new ArrayList<FlowGroup>(groupMaps.size());
        for (Map<String, Object> map : groupMaps) {
            List<String> members = new ArrayList<String>();
            Object rawMembers = map.get("memberFlowNodeKeys");
            if (rawMembers instanceof List) {
                for (Object member : (List<?>) rawMembers) {
                    if (member != null && !String.valueOf(member).trim().isEmpty()) {
                        members.add(String.valueOf(member).trim());
                    }
                }
            }
            String type = str(map.get("type"));
            String requirement = str(map.get("requirement"));
            groups.add(new FlowGroup(str(map.get("groupKey")),
                    type == null || type.trim().isEmpty() ? FlowGroupType.SUBFLOW
                            : FlowGroupType.valueOf(type.trim().toUpperCase(java.util.Locale.ROOT)),
                    requirement == null || requirement.trim().isEmpty() ? ExecutionRequirement.REQUIRED
                            : ExecutionRequirement.valueOf(requirement.trim().toUpperCase(java.util.Locale.ROOT)),
                    members, str(map.get("conditionEvaluatorId")), str(map.get("parentGroupKey"))));
        }
        return groups;
    }

    /**
     * <p>编译结果。</p>
     *
     * @author zhouxinlei
     * @since 2026-08-06
     */
    public static final class CompileResult {
        private List<Map<String, Object>> edges = Collections.emptyList();
        private final List<String> diagnostics = new ArrayList<String>();
        private final List<String> orderedFlowNodeKeys = new ArrayList<String>();

        /**
         * 获取系统编译的边。
         *
         * @return 不可变边列表
         */
        public List<Map<String, Object>> edges() {
            return edges;
        }

        /**
         * 获取编译诊断消息。
         *
         * @return 诊断列表
         */
        public List<String> diagnostics() {
            return diagnostics;
        }

        /**
         * 获取按任务固定依赖编译出的节点顺序。
         *
         * @return 不包含 Blueprint 协议入口的稳定节点键
         */
        public List<String> orderedFlowNodeKeys() {
            return Collections.unmodifiableList(orderedFlowNodeKeys);
        }

        /**
         * 判断编译是否通过。
         *
         * @return 无诊断错误时返回 true
         */
        public boolean valid() {
            return diagnostics.isEmpty();
        }

        /**
         * 构造编译结果值对象。
         *
         * <p>供编译器自身与宿主装配/测试复用，避免调用方直接依赖可变字段。</p>
         *
         * @param edges               系统编译的边
         * @param orderedFlowNodeKeys 固定依赖编译出的节点顺序
         * @return 编译结果
         */
        public static CompileResult of(List<Map<String, Object>> edges,
                                       List<String> orderedFlowNodeKeys) {
            CompileResult result = new CompileResult();
            result.edges = edges == null ? Collections.<Map<String, Object>>emptyList() : edges;
            if (orderedFlowNodeKeys != null) {
                result.orderedFlowNodeKeys.addAll(orderedFlowNodeKeys);
            }
            return result;
        }
    }

    /**
     * 端点Entry。
     *
     * @author zhouxinlei
     * @since 2026-08-06
     */
    private static final class EndpointEntry {
        final FlowExecution execution;
        final FlowTaskDescriptor descriptor;

        private EndpointEntry(FlowExecution execution, FlowTaskDescriptor descriptor) {
            this.execution = execution;
            this.descriptor = descriptor;
        }
    }
}
