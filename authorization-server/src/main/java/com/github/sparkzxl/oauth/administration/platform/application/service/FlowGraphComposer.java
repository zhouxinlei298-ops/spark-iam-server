package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.blueprint.FixedFlowStep;
import com.github.sparkzxl.iam.flow.blueprint.FlowSlot;
import com.github.sparkzxl.iam.flow.blueprint.FlowTypeBlueprint;
import com.github.sparkzxl.iam.flow.graph.*;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import com.github.sparkzxl.iam.flow.task.VirtualFlowNode;
import java.util.*;
import com.github.sparkzxl.oauth.administration.platform.application.blueprint.BrowserFlowBlueprintContributor;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphEdgeVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphGroupVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphNodeRoutingVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphNodeVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphViewMode;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 将固定 Blueprint 与实际 FlowExecution/FlowEdge 组合为完整图。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-05 10:00:00
 */
@Component
public class FlowGraphComposer {

    private static final String NODE_KIND_FLOW_SLOT = "FLOW_SLOT";
    private static final String NODE_KIND_TASK = "TASK";
    private static final String NODE_KIND_TERMINAL = "TERMINAL";
    private static final String NODE_KIND_PROTOCOL_INGRESS = "PROTOCOL_INGRESS";
    private static final String BROWSER_INGRESS_NODE_KEY = "user-agent-ingress";
    private static final String BROWSER_INGRESS_LABEL = "浏览器发起授权";
    private static final String BROWSER_INGRESS_EDGE_LABEL = "授权请求";
    private static final String FLOW_SLOT_LABEL = "身份编排插槽";

    private final FlowTypeBlueprintRegistry blueprintRegistry;
    private final FlowTaskRegistry taskRegistry;

    /**
     * FlowGraphComposer构造器。
     *
     * @param blueprintRegistry 蓝图注册表参数
     * @param taskRegistry      任务注册表参数
     */
    public FlowGraphComposer(FlowTypeBlueprintRegistry blueprintRegistry, FlowTaskRegistry taskRegistry) {
        this.blueprintRegistry = blueprintRegistry;
        this.taskRegistry = taskRegistry;
    }

    /**
     * 组合完整图。
     *
     * @param flowKey    Flow 标识键
     * @param flowType   Flow 类型
     * @param version    定义版本
     * @param status     定义状态
     * @param source     图来源
     * @param executions 实际执行节点
     * @param edges      实际结果边
     * @return 完整拓扑图，不存在 Blueprint 时附带诊断
     */
    public FlowGraphVO compose(String flowKey, String flowType, Integer version, String status, String source,
                               List<ExecutionView> executions, List<EdgeView> edges) {
        return compose(flowKey, flowType, version, status, source, executions, edges,
                Collections.<GroupView>emptyList());
    }

    /**
     * 组装图，并把显式组定义与节点所属组一并投影。
     *
     * @param groups     显式组定义；null 视为无组
     * @param flowKey    流程键参数
     * @param flowType   流程类型参数
     * @param version    版本号
     * @param status     状态
     * @param source     来源参数
     * @param executions 执行参数
     * @param edges      连线参数
     * @return 结果对象
     */
    public FlowGraphVO compose(String flowKey, String flowType, Integer version, String status, String source,
                               List<ExecutionView> executions, List<EdgeView> edges, List<GroupView> groups) {
        return compose(flowKey, flowType, version, status, source, executions, edges, groups,
                FlowGraphViewMode.RUNTIME);
    }

    /**
     * 组装完整图，并按请求选择运行图或管理员业务图。
     *
     * <p>SIMPLIFIED 不生成新的存储定义：它只折叠运行图中的确定性终止和同目标转移，
     * 保留主链、组分支与目标不同的业务分支。</p>
     *
     * @param flowKey    流程键参数
     * @param flowType   流程类型参数
     * @param version    版本号
     * @param status     状态
     * @param source     来源参数
     * @param executions 执行参数
     * @param edges      连线参数
     * @param groups     组参数
     * @param viewMode   viewMode参数
     * @return 结果对象
     */
    public FlowGraphVO compose(String flowKey, String flowType, Integer version, String status, String source,
                               List<ExecutionView> executions, List<EdgeView> edges, List<GroupView> groups,
                               FlowGraphViewMode viewMode) {
        FlowGraphViewMode effectiveViewMode = viewMode == null ? FlowGraphViewMode.RUNTIME : viewMode;
        FlowGraphVO graph = base(flowKey, flowType, version, status, source);
        graph.setGroups(groupViews(groups));
        FlowTypeBlueprint blueprint = blueprintRegistry.find(flowType);
        if (blueprint == null) {
            graph.setDiagnostics(Collections.singletonList("未注册 FlowType Blueprint: " + flowType));
            graph.setValid(false);
            return graph;
        }
        List<ExecutionView> actualExecutions = executions == null ? Collections.emptyList() : executions;
        List<FlowGraphNodeVO> nodes = new ArrayList<FlowGraphNodeVO>();
        Map<String, String> blueprintIds = new LinkedHashMap<String, String>();
        for (VirtualFlowNode node : blueprint.virtualNodes()) {
            if (!(node instanceof FixedFlowStep)) {
                continue;
            }
            FixedFlowStep step = (FixedFlowStep) node;
            nodes.add(fixedNode(step));
            blueprintIds.put(step.id().substring(step.id().lastIndexOf(':') + 1), step.id());
        }
        List<FlowGraphNodeVO> executionNodes = new ArrayList<FlowGraphNodeVO>();
        Map<String, String> groupKeyByFlowNodeKey = groupKeyByMember(groups);
        for (ExecutionView execution : actualExecutions) {
            FlowGraphNodeVO node = executionNode(execution);
            node.setGroupKey(groupKeyByFlowNodeKey.get(execution.flowNodeKey()));
            executionNodes.add(node);
            nodes.add(node);
        }

        if (executionNodes.isEmpty()) {
            for (FlowSlot slot : blueprint.slots()) {
                nodes.add(slotNode(slot));
            }
        }
        List<FlowGraphEdgeVO> graphEdges = new ArrayList<FlowGraphEdgeVO>();
        for (FlowEdge edge : blueprint.fixedEdges()) {
            graphEdges.add(fixedEdge(edge, blueprint.flowType(), blueprintIds, executionNodes));
        }
        for (EdgeView edge : edges == null ? Collections.<EdgeView>emptyList() : edges) {
            graphEdges.add(executionEdge(edge));
        }
        addBrowserIngressProjection(nodes, graphEdges, blueprint.flowType());
        addTerminalResultNodes(nodes, graphEdges);
        graph.setNodes(nodes);
        graph.setEdges(graphEdges);
        graph.setDiagnostics(Collections.emptyList());
        graph.setValid(true);
        graph.setViewMode(effectiveViewMode);
        graph.setRuntimeEdgeCount(graphEdges.size());
        if (effectiveViewMode == FlowGraphViewMode.SIMPLIFIED) {
            simplifyRuntimeGraph(graph);
        }
        return graph;
    }

    private FlowGraphVO base(String flowKey, String flowType, Integer version, String status, String source) {
        FlowGraphVO graph = new FlowGraphVO();
        graph.setFlowKey(flowKey);
        graph.setFlowType(flowType);
        graph.setVersion(version);
        graph.setStatus(status);
        graph.setSource(source);
        return graph;
    }

    private FlowGraphNodeVO fixedNode(FixedFlowStep step) {
        FlowGraphNodeVO node = new FlowGraphNodeVO();
        node.setId(step.id());
        node.setKind(step.kind());
        node.setLabel(step.label());
        node.setActorId(step.actorId().value());
        node.setConfigurable(false);
        return node;
    }

    private FlowGraphNodeVO slotNode(FlowSlot slot) {
        FlowGraphNodeVO node = new FlowGraphNodeVO();
        node.setId(FlowGraphIdentifier.slotNode(slot.id()));
        node.setKind(NODE_KIND_FLOW_SLOT);
        node.setLabel(FLOW_SLOT_LABEL);
        node.setActorId(slot.actorId().value());
        node.setConfigurable(true);
        return node;
    }

    private FlowGraphNodeVO executionNode(ExecutionView execution) {
        FlowTask task = taskRegistry.find(execution.taskId());
        FlowGraphNodeVO node = new FlowGraphNodeVO();
        node.setId(FlowGraphIdentifier.executionNode(execution.flowNodeKey()));
        node.setFlowNodeKey(execution.flowNodeKey());
        node.setKind(NODE_KIND_TASK);
        node.setTaskId(execution.taskId());
        node.setLabel(task == null || blank(task.displayName()) ? execution.taskId() : task.displayName());
        FlowActorId actorId = task == null || task.descriptor().metaData().actorId() == null
                ? FlowActorId.AUTH_SERVER : task.descriptor().metaData().actorId();
        node.setActorId(actorId.value());
        node.setConfigurable(true);
        node.setRequirement(execution.requirement());
        node.setConditionEvaluatorId(execution.conditionEvaluatorId());
        if (task != null) {
            if (!task.descriptor().interactionDefinitions().isEmpty()) {
                InteractionDefinition first = task.descriptor().interactionDefinitions().iterator().next();
                node.setInteractionType(first.type());
            }
            List<String> outcomes = new ArrayList<String>();
            for (FlowOutcome outcome : task.descriptor().outcomes()) {
                outcomes.add(outcome.value());
            }
            node.setDeclaredOutcomes(outcomes);
            List<FlowGraphNodeRoutingVO> routing = new ArrayList<FlowGraphNodeRoutingVO>();
            for (FlowOutcome outcome : task.descriptor().outcomes()) {
                FlowRouteDirective directive = task.descriptor().routingPolicy().directiveFor(outcome);
                routing.add(new FlowGraphNodeRoutingVO(outcome.value(),
                        directive == null ? null : directive.name()));
            }
            node.setDeclaredRouting(routing);
            node.setDeclaredEvaluatorIds(new ArrayList<String>(task.descriptor().evaluatorIds()));
        }
        return node;
    }

    private FlowGraphEdgeVO fixedEdge(FlowEdge edge, FlowType flowType, Map<String, String> blueprintIds,
                                      List<FlowGraphNodeVO> executionNodes) {
        FlowGraphEdgeVO result = new FlowGraphEdgeVO();
        result.setId(edge.edgeKey());
        result.setOutcome(edge.outcome() == null ? null : edge.outcome().value());
        result.setDefaultEdge(edge.defaultEdge());
        result.setRouteDirective(edge.routeDirective() == null ? null : edge.routeDirective().name());
        result.setSourceId(resolveEndpoint(edge.sourceFlowNodeKey(), flowType, blueprintIds, executionNodes, false));
        result.setTargetId(resolveEndpoint(edge.targetFlowNodeKey(), flowType, blueprintIds, executionNodes, true));
        return result;
    }

    private String resolveEndpoint(String endpoint, FlowType flowType, Map<String, String> blueprintIds,
                                   List<FlowGraphNodeVO> executions, boolean target) {
        if (endpoint == null) return null;
        if (FlowGraphIdentifier.isSlotNode(endpoint)) {
            if (executions.isEmpty()) return endpoint;
            return target ? executions.get(0).getId() : executions.get(executions.size() - 1).getId();
        }
        String fixed = blueprintIds.get(endpoint);
        return fixed == null ? FlowGraphIdentifier.protocolNode(flowType, endpoint) : fixed;
    }

    private FlowGraphEdgeVO executionEdge(EdgeView edge) {
        FlowGraphEdgeVO result = new FlowGraphEdgeVO();
        result.setId(FlowGraphIdentifier.edge(edge.edgeKey()));
        result.setSourceId(FlowGraphIdentifier.executionNode(edge.sourceFlowNodeKey()));
        result.setTargetId(edge.targetFlowNodeKey() == null
                ? FlowGraphIdentifier.resultNode(edge.edgeKey()) : FlowGraphIdentifier.executionNode(edge.targetFlowNodeKey()));
        result.setOutcome(edge.outcome());
        result.setLabel(edge.label());
        result.setRouteDirective(edge.routeDirective());
        return result;
    }

    /**
     * 浏览器授权由用户代理发起，但该请求不是可编排的 FlowTask。
     * 仅在图投影中补充入站节点，保留 USER_AGENT 到 AUTH_SERVER 的泳道交互。
     */
    private void addBrowserIngressProjection(List<FlowGraphNodeVO> nodes, List<FlowGraphEdgeVO> edges,
                                             FlowType flowType) {
        if (flowType != FlowType.BROWSER) {
            return;
        }
        String endpointId = FlowGraphIdentifier.protocolNode(FlowType.BROWSER,
                BrowserFlowBlueprintContributor.AUTHORIZATION_ENTRY_ID);
        boolean endpointPresent = false;
        for (FlowGraphNodeVO node : nodes) {
            if (endpointId.equals(node.getId())) {
                endpointPresent = true;
                break;
            }
        }
        if (!endpointPresent) {
            return;
        }
        FlowGraphNodeVO ingress = new FlowGraphNodeVO();
        ingress.setId(FlowGraphIdentifier.protocolNode(FlowType.BROWSER, BROWSER_INGRESS_NODE_KEY));
        ingress.setKind(NODE_KIND_PROTOCOL_INGRESS);
        ingress.setLabel(BROWSER_INGRESS_LABEL);
        ingress.setActorId(FlowActorId.USER_AGENT.value());
        ingress.setConfigurable(false);
        nodes.add(ingress);

        FlowGraphEdgeVO request = new FlowGraphEdgeVO();
        request.setId(FlowGraphIdentifier.protocolSuccessEdge(FlowType.BROWSER, BROWSER_INGRESS_NODE_KEY));
        request.setSourceId(ingress.getId());
        request.setTargetId(endpointId);
        request.setOutcome(FlowOutcome.SUCCESS.value());
        request.setLabel(BROWSER_INGRESS_EDGE_LABEL);
        request.setDefaultEdge(false);
        edges.add(request);
    }

    /**
     * 为所有终止结果边补齐可视化终点。
     *
     * <p>结果不是隐含的画布占位符：它属于同一份有向图定义，必须有稳定节点 ID，
     * 这样前端校验、场景 trace 与布局都不会面对悬空 target。</p>
     *
     * @param nodes 当前图节点
     * @param edges 当前图边
     */
    private void addTerminalResultNodes(List<FlowGraphNodeVO> nodes, List<FlowGraphEdgeVO> edges) {
        Map<String, FlowGraphNodeVO> nodesById = new LinkedHashMap<String, FlowGraphNodeVO>();
        for (FlowGraphNodeVO node : nodes) {
            nodesById.put(node.getId(), node);
        }
        for (FlowGraphEdgeVO edge : edges) {
            String targetId = edge.getTargetId();
            if (!FlowGraphIdentifier.isResultNode(targetId) || nodesById.containsKey(targetId)) {
                continue;
            }
            FlowGraphNodeVO result = new FlowGraphNodeVO();
            result.setId(targetId);
            result.setKind(NODE_KIND_TERMINAL);
            result.setLabel(terminalLabel(edge));
            result.setActorId(FlowActorId.AUTH_SERVER.value());
            result.setConfigurable(false);
            nodes.add(result);
            nodesById.put(targetId, result);
        }
    }

    private static String terminalLabel(FlowGraphEdgeVO edge) {
        String outcome = blank(edge.getOutcome()) ? "结果" : edge.getOutcome();
        return "结束（" + outcome + "）";
    }

    /**
     * 折叠运行图为管理员业务视图。
     *
     * <p>规则保持保守：目标不同的分支一定保留；同目标的次要结果和确定性终止边折叠为
     * 节点元数据或统一出口。因此未来真实多目标 outcome 不会被该方法丢弃。</p>
     */
    private static void simplifyRuntimeGraph(FlowGraphVO graph) {
        List<FlowGraphEdgeVO> runtimeEdges = new ArrayList<FlowGraphEdgeVO>(graph.getEdges());
        Map<String, String> primaryTargetBySource = new LinkedHashMap<String, String>();
        for (FlowGraphEdgeVO edge : runtimeEdges) {
            if (isTerminalProjection(edge)) {
                continue;
            }
            String previous = primaryTargetBySource.get(edge.getSourceId());
            if (FlowOutcome.SUCCESS.value().equals(edge.getOutcome()) || previous == null) {
                primaryTargetBySource.put(edge.getSourceId(), edge.getTargetId());
            }
        }

        List<FlowGraphEdgeVO> simplifiedEdges = new ArrayList<FlowGraphEdgeVO>();
        boolean hasComplete = false;
        boolean hasProtocolFailure = false;
        Set<String> completedSources = new HashSet<String>();
        Set<String> protocolFailureSources = new HashSet<String>();
        for (FlowGraphEdgeVO edge : runtimeEdges) {
            String targetId = edge.getTargetId();
            if (!isTerminalProjection(edge)) {
                String primaryTarget = primaryTargetBySource.get(edge.getSourceId());
                if (!FlowOutcome.SUCCESS.value().equals(edge.getOutcome())
                        && targetId.equals(primaryTarget)) {
                    continue;
                }
                simplifiedEdges.add(edge);
                continue;
            }

            boolean protocolFailure = FlowRouteDirective.PROTOCOL_FAILURE.equals(directiveOf(edge))
                    || FlowOutcome.ERROR.value().equals(edge.getOutcome());
            // 同一源节点的多条终止边折叠到同一出口（如 SUCCESS 与 SKIPPED 都结束），去重避免产生重复边 id。
            if (protocolFailure ? !protocolFailureSources.add(edge.getSourceId())
                    : !completedSources.add(edge.getSourceId())) {
                continue;
            }
            FlowGraphEdgeVO terminalEdge = new FlowGraphEdgeVO();
            terminalEdge.setId("edge:simplified:" + (protocolFailure ? "protocol-failure" : "complete")
                    + ":" + edge.getSourceId());
            terminalEdge.setSourceId(edge.getSourceId());
            terminalEdge.setTargetId(protocolFailure ? "terminal:protocol-failure" : "terminal:complete");
            terminalEdge.setOutcome(protocolFailure ? FlowOutcome.ERROR.value() : FlowOutcome.SUCCESS.value());
            terminalEdge.setLabel(protocolFailure ? "协议失败" : "完成");
            terminalEdge.setDefaultEdge(Boolean.FALSE);
            terminalEdge.setRouteDirective(protocolFailure
                    ? FlowRouteDirective.PROTOCOL_FAILURE.name() : FlowRouteDirective.TERMINATE.name());
            simplifiedEdges.add(terminalEdge);
            hasProtocolFailure |= protocolFailure;
            hasComplete |= !protocolFailure;
        }

        List<FlowGraphNodeVO> simplifiedNodes = new ArrayList<FlowGraphNodeVO>();
        for (FlowGraphNodeVO node : graph.getNodes()) {
            if (!FlowGraphIdentifier.isResultNode(node.getId())) {
                simplifiedNodes.add(node);
            }
        }
        if (hasComplete) {
            simplifiedNodes.add(terminalNode("terminal:complete", "完成"));
        }
        if (hasProtocolFailure) {
            simplifiedNodes.add(terminalNode("terminal:protocol-failure", "协议失败"));
        }
        graph.setEdges(simplifiedEdges);
        graph.setNodes(simplifiedNodes);
    }

    private static boolean isTerminalProjection(FlowGraphEdgeVO edge) {
        return edge.getTargetId() == null
                || FlowGraphIdentifier.isResultNode(edge.getTargetId());
    }

    private static FlowGraphNodeVO terminalNode(String id, String label) {
        FlowGraphNodeVO node = new FlowGraphNodeVO();
        node.setId(id);
        node.setKind(NODE_KIND_TERMINAL);
        node.setLabel(label);
        node.setActorId(FlowActorId.AUTH_SERVER.value());
        node.setConfigurable(false);
        return node;
    }

    private static FlowRouteDirective directiveOf(FlowGraphEdgeVO edge) {
        String value = edge.getRouteDirective();
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return FlowRouteDirective.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * <p>运行定义的脱敏节点投影。</p>
     *
     * @author zhouxinlei
     * @since 2026-08-05
     */
    public static final class ExecutionView {
        private final String flowNodeKey;
        private final String taskId;
        private final String requirement;
        private final String conditionEvaluatorId;

        /**
         * ExecutionView构造器。
         *
         * @param flowNodeKey          流程节点键参数
         * @param taskId               任务ID
         * @param requirement          requirement参数
         * @param conditionEvaluatorId 条件EvaluatorID
         */
        public ExecutionView(String flowNodeKey, String taskId, String requirement, String conditionEvaluatorId) {
            this.flowNodeKey = flowNodeKey;
            this.taskId = taskId;
            this.requirement = requirement;
            this.conditionEvaluatorId = conditionEvaluatorId;
        }

        /**
         * 流程节点键。
         *
         * @return 字符串结果
         */
        public String flowNodeKey() {
            return flowNodeKey;
        }

        /**
         * 任务ID。
         *
         * @return 字符串结果
         */
        public String taskId() {
            return taskId;
        }

        /**
         * 要求。
         *
         * @return 字符串结果
         */
        public String requirement() {
            return requirement;
        }

        /**
         * 条件评估器ID。
         *
         * @return 字符串结果
         */
        public String conditionEvaluatorId() {
            return conditionEvaluatorId;
        }
    }

    /**
     * 投影组定义，成员顺序保持不变。
     *
     * @param groups 显式组定义
     * @return 组视图；无组时返回空列表
     */
    private static List<FlowGraphGroupVO> groupViews(List<GroupView> groups) {
        List<FlowGraphGroupVO> result = new ArrayList<>();
        if (groups == null) {
            return result;
        }
        for (GroupView group : groups) {
            if (group == null) {
                continue;
            }
            FlowGraphGroupVO view = new FlowGraphGroupVO();
            view.setGroupKey(group.groupKey());
            view.setType(group.type());
            view.setRequirement(group.requirement());
            view.setConditionEvaluatorId(group.conditionEvaluatorId());
            view.setParentGroupKey(group.parentGroupKey());
            view.setMemberFlowNodeKeys(group.memberFlowNodeKeys() == null ? new ArrayList<>() : new ArrayList<>(group.memberFlowNodeKeys()));
            result.add(view);
        }
        return result;
    }

    /**
     * 建立"成员执行键 → 所属组键"索引；同一节点出现在多个组时以首个组为准（校验层会拒绝该结构）。
     *
     * @param groups 显式组定义
     * @return 成员到组键的索引
     */
    private static Map<String, String> groupKeyByMember(List<GroupView> groups) {
        Map<String, String> result = new LinkedHashMap<String, String>();
        if (groups == null) {
            return result;
        }
        for (GroupView group : groups) {
            if (group == null || group.memberFlowNodeKeys() == null) {
                continue;
            }
            for (String member : group.memberFlowNodeKeys()) {
                result.putIfAbsent(member, group.groupKey());
            }
        }
        return result;
    }

    /**
     * <p>运行定义的脱敏结果边投影。</p>
     *
     * @author zhouxinlei
     * @since 2026-08-05
     */
    public static final class EdgeView {
        private final String edgeKey;
        private final String sourceFlowNodeKey;
        private final String targetFlowNodeKey;
        private final String outcome;
        private final String label;
        private final boolean defaultEdge;
        private final String routeDirective;

        /**
         * EdgeView构造器。
         *
         * @param edgeKey           连线键参数
         * @param sourceFlowNodeKey 来源流程节点键参数
         * @param targetFlowNodeKey 目标流程节点键参数
         * @param outcome           outcome参数
         * @param label             label参数
         * @param defaultEdge       默认连线参数
         */
        public EdgeView(String edgeKey, String sourceFlowNodeKey, String targetFlowNodeKey, String outcome,
                        String label, boolean defaultEdge) {
            this(edgeKey, sourceFlowNodeKey, targetFlowNodeKey, outcome, label, defaultEdge, null);
        }

        /**
         * EdgeView构造器。
         *
         * @param edgeKey           连线键参数
         * @param sourceFlowNodeKey 来源流程节点键参数
         * @param targetFlowNodeKey 目标流程节点键参数
         * @param outcome           outcome参数
         * @param label             label参数
         * @param defaultEdge       默认连线参数
         * @param routeDirective    routeDirective参数
         */
        public EdgeView(String edgeKey, String sourceFlowNodeKey, String targetFlowNodeKey, String outcome,
                        String label, boolean defaultEdge, String routeDirective) {
            this.edgeKey = edgeKey;
            this.sourceFlowNodeKey = sourceFlowNodeKey;
            this.targetFlowNodeKey = targetFlowNodeKey;
            this.outcome = outcome;
            this.label = label;
            this.defaultEdge = defaultEdge;
            this.routeDirective = routeDirective;
        }

        /**
         * 连线键。
         *
         * @return 字符串结果
         */
        public String edgeKey() {
            return edgeKey;
        }

        /**
         * 来源流程节点键。
         *
         * @return 字符串结果
         */
        public String sourceFlowNodeKey() {
            return sourceFlowNodeKey;
        }

        /**
         * 目标流程节点键。
         *
         * @return 字符串结果
         */
        public String targetFlowNodeKey() {
            return targetFlowNodeKey;
        }

        /**
         * 结果。
         *
         * @return 字符串结果
         */
        public String outcome() {
            return outcome;
        }

        /**
         * 标签。
         *
         * @return 字符串结果
         */
        public String label() {
            return label;
        }

        /**
         * 默认连线。
         *
         * @return 是否成功
         */
        public boolean defaultEdge() {
            return defaultEdge;
        }

        /**
         * 路由指令。
         *
         * @return 字符串结果
         */
        public String routeDirective() {
            return routeDirective;
        }
    }

    /**
     * <p>显式组定义的脱敏投影。</p>
     *
     * @author zhouxinlei
     * @since 2026-08-05
     */
    public static final class GroupView {
        private final String groupKey;
        private final String type;
        private final String requirement;
        private final String conditionEvaluatorId;
        private final String parentGroupKey;
        private final List<String> memberFlowNodeKeys;

        /**
         * GroupView构造器。
         *
         * @param groupKey             组键参数
         * @param type                 类型参数
         * @param requirement          requirement参数
         * @param conditionEvaluatorId 条件EvaluatorID
         * @param parentGroupKey       父级组键参数
         * @param memberFlowNodeKeys   member流程节点键参数
         */
        public GroupView(String groupKey, String type, String requirement, String conditionEvaluatorId,
                         String parentGroupKey, List<String> memberFlowNodeKeys) {
            this.groupKey = groupKey;
            this.type = type;
            this.requirement = requirement;
            this.conditionEvaluatorId = conditionEvaluatorId;
            this.parentGroupKey = parentGroupKey;
            this.memberFlowNodeKeys = memberFlowNodeKeys;
        }

        /**
         * 组键。
         *
         * @return 字符串结果
         */
        public String groupKey() {
            return groupKey;
        }

        /**
         * 类型。
         *
         * @return 字符串结果
         */
        public String type() {
            return type;
        }

        /**
         * 要求。
         *
         * @return 字符串结果
         */
        public String requirement() {
            return requirement;
        }

        /**
         * 条件EvaluatorID。
         *
         * @return 字符串结果
         */
        public String conditionEvaluatorId() {
            return conditionEvaluatorId;
        }

        /**
         * 父级组键。
         *
         * @return 字符串结果
         */
        public String parentGroupKey() {
            return parentGroupKey;
        }

        /**
         * member流程节点键。
         *
         * @return 结果列表，无匹配记录时为空
         */
        public List<String> memberFlowNodeKeys() {
            return memberFlowNodeKeys;
        }
    }
}
