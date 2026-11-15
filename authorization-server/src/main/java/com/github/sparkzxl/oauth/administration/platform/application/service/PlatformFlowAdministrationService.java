package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.graph.FlowOutcome;
import com.github.sparkzxl.iam.flow.graph.FlowRouteDirective;
import com.github.sparkzxl.iam.flow.graph.FlowTaskRole;
import com.github.sparkzxl.iam.flow.graph.InteractionDefinition;
import com.github.sparkzxl.iam.flow.task.ConditionEvaluator;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import com.github.sparkzxl.iam.server.event.AuthorizationServerCorrelation;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphValidationResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftMutationPreview;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftNodeInsertDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventType;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphViewMode;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowListVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowVersionVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TaskCapabilities;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowEdge;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowGroup;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.FlowSecurityAuditContext;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.FlowPublicationSecurityAuditPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.github.sparkzxl.oauth.administration.platform.application.service.FlowDraftGraphSupport.*;

/**
 * 平台默认 Flow 管理服务。
 *
 * <p>实现 DRAFT -> PUBLISHED -> RETIRED 生命周期管理：
 * <ul>
 *   <li>基于当前已发布版本创建草稿</li>
 *   <li>原子发布：旧版本 RETIRED，新版本 PUBLISHED</li>
 *   <li>退役非当前版本</li>
 *   <li>版本历史查询</li>
 * </ul>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformFlowAdministrationService {

    private final PlatformFlowDefinitionRepository definitionRepository;
    private final PlatformFlowExecutionRepository executionRepository;
    private final PlatformFlowEdgeRepository edgeRepository;
    private final PlatformFlowGroupRepository platformFlowGroupRepository;
    private final FlowContentHashCalculator hashCalculator;
    private final FlowPublishValidator publishValidator;
    private final FlowTaskRegistry taskRegistry;
    private final FlowEventOutboxPublisher eventOutboxPublisher;
    private final FlowPublicationSecurityAuditPublisher flowPublicationSecurityAuditPublisher;
    private final FlowMetricsRecorder metricsRecorder;
    private final FlowGraphQueryService flowGraphQueryService;
    private final FlowTopologyCompilationService topologyCompilationService;
    private final FlowDraftImpactAnalyzer draftImpactAnalyzer;
    private final CurrentSubjectProvider currentSubjectProvider;

    /**
     * 只读版本图；任务配置不会进入响应。
     *
     * @param flowKey 流程键参数
     * @param version 版本号
     * @return 结果对象
     */
    public FlowGraphVO getVersionGraph(String flowKey,
                                       Integer version) {
        return flowGraphQueryService.platformVersionGraph(flowKey, version, FlowGraphViewMode.RUNTIME);
    }

    /**
     * 只读版本图；SIMPLIFIED 供默认展示，RUNTIME 供审计诊断。
     *
     * @param flowKey  流程键参数
     * @param version  版本号
     * @param viewMode viewMode参数
     * @return 结果对象
     */
    public FlowGraphVO getVersionGraph(String flowKey,
                                       Integer version,
                                       FlowGraphViewMode viewMode) {
        return flowGraphQueryService.platformVersionGraph(flowKey, version, viewMode);
    }

    /**
     * 只读草稿图；供发布前审阅使用。
     *
     * @param draftId 草稿ID
     * @return 结果对象
     */
    public FlowGraphVO getDraftGraph(Long draftId) {
        return flowGraphQueryService.platformDraftGraph(draftId, FlowGraphViewMode.RUNTIME);
    }

    /**
     * 只读草稿图；SIMPLIFIED 供默认展示，RUNTIME 供审计诊断。
     *
     * @param draftId  草稿ID
     * @param viewMode viewMode参数
     * @return 结果对象
     */
    public FlowGraphVO getDraftGraph(Long draftId, FlowGraphViewMode viewMode) {
        return flowGraphQueryService.platformDraftGraph(draftId, viewMode);
    }

    /**
     * 列出所有 FlowType 的当前发布版本和草稿。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public List<PlatformFlowListVO> listPlatformFlows() {
        List<PlatformFlowDefinition> all = definitionRepository.list(
                new LambdaQueryWrapper<PlatformFlowDefinition>()
                        .orderByAsc(PlatformFlowDefinition::getFlowType)
                        .orderByDesc(PlatformFlowDefinition::getVersion));

        Map<String, PlatformFlowListVO> grouped = new LinkedHashMap<>();
        for (PlatformFlowDefinition def : all) {
            PlatformFlowListVO entry = grouped.computeIfAbsent(def.getFlowType(), this::newPlatformFlowList);
            PlatformFlowVersionVO versionInfo = toPlatformFlowVersion(def);
            if ("PUBLISHED".equals(def.getStatus())) {
                entry.setPublished(versionInfo);
            } else if ("DRAFT".equals(def.getStatus())) {
                entry.getDrafts().add(versionInfo);
            } else if ("RETIRED".equals(def.getStatus())) {
                entry.getRetired().add(versionInfo);
            }
        }
        return new ArrayList<>(grouped.values());
    }

    /**
     * 列出指定 Flow 类型当前运行时可配置的 FlowTask。
     *
     * @param flowType Flow 类型
     * @return 已注册任务信息
     */
    public List<Map<String, Object>> listRegisteredTasks(FlowType flowType) {
        return taskRegistry.tasks(flowType).stream()
                .filter(task -> task.descriptor() != null
                        && task.descriptor().role() != FlowTaskRole.ENDPOINT_ENTRY)
                .map(task -> {
                    Map<String, Object> taskInfo = new LinkedHashMap<>();
                    taskInfo.put("id", task.id());
                    taskInfo.put("displayName", displayNameOf(task));
                    taskInfo.put("role", task.descriptor().role().name());
                    taskInfo.put("interactionTypes", interactionTypesOf(task));
                    taskInfo.put("routingSummary", routingSummaryOf(task));
                    return taskInfo;
                })
                .collect(Collectors.toList());
    }

    /**
     * 列出指定 Flow 类型当前运行时可配置的条件评估器。
     *
     * @param flowType Flow 类型
     * @param taskId   任务ID
     * @return 已注册条件评估器信息
     */
    public List<Map<String, Object>> listConditionEvaluators(FlowType flowType, String taskId) {
        FlowTask task = isBlank(taskId) ? null : taskRegistry.find(taskId);
        return taskRegistry.conditionEvaluators(flowType).stream()
                .filter(evaluator -> task == null || task.descriptor().evaluatorIds().contains(evaluator.id()))
                .map(evaluator -> {
                    Map<String, Object> evaluatorInfo = new LinkedHashMap<>();
                    evaluatorInfo.put("id", evaluator.id());
                    evaluatorInfo.put("displayName", displayNameOf(evaluator));
                    return evaluatorInfo;
                })
                .collect(Collectors.toList());
    }

    /**
     * 兼容没有 taskId 的旧管理端查询；新编辑器应传入当前任务 ID。
     *
     * @param flowType 流程类型参数
     * @return 结果列表，无匹配记录时为空
     */
    public List<Map<String, Object>> listConditionEvaluators(FlowType flowType) {
        return listConditionEvaluators(flowType, null);
    }

    /**
     * 基于当前已发布版本创建草稿。
     *
     * @param flowType Flow 类型
     * @return 新建的草稿信息
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createDraft(String flowType) {
        PlatformFlowDefinition current = getCurrentPublished(flowType);
        int nextVersion = getNextVersion(current != null ? current.getFlowKey() : null, flowType);
        String flowKey = current != null ? current.getFlowKey() : deriveFlowKey(flowType);

        PlatformFlowDefinition draft = new PlatformFlowDefinition()
                .setFlowKey(flowKey)
                .setFlowType(flowType)
                .setVersion(nextVersion)
                .setStatus("DRAFT")
                .setEnabled(true)
                .setLockVersion(0);
        definitionRepository.save(draft);

        // 从当前版本复制 Execution
        if (current != null) {
            copyExecutionsAndEdges(current.getId(), draft.getId());
        }

        return toVersionInfo(draft);
    }

    /**
     * 获取草稿图聚合（元数据、Execution 节点和结果边）。
     *
     * @param draftId 草稿ID
     * @return 键值对结果
     */
    public Map<String, Object> getDraft(Long draftId) {
        return FlowDraftReadCommands.draft(new FlowDraftReadCommands.Scope<PlatformFlowDefinition>() {
            @Override
            public PlatformFlowDefinition requireDraft(Long draftId) {
                PlatformFlowDefinition def = definitionRepository.getById(draftId);
                ArgumentAssert.notNull(def, "Flow 定义不存在");
                return def;
            }

            @Override
            public String flowType(PlatformFlowDefinition draft) {
                return draft.getFlowType();
            }

            @Override
            public Map<String, Object> versionInfo(PlatformFlowDefinition draft) {
                return toVersionInfo(draft);
            }

            @Override
            public List<Map<String, Object>> loadExecutions(Long draftId, String flowType) {
                return getExecutions(draftId, flowType);
            }

            @Override
            public List<Map<String, Object>> loadEdges(Long draftId) {
                return getEdges(draftId);
            }
        }, draftId);
    }

    /**
     * 原子保存草稿元数据、节点、边和场景引用声明。
     *
     * <p>场景持久化将在场景生命周期表落地后接入；当前仅接受其声明，避免客户端误以为
     * 保存节点会自动改写场景路径。</p>
     *
     * @param draftId 草稿ID
     * @param graph   图参数
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDraftGraph(Long draftId, FlowDraftGraphUpdateDTO graph) {
        return FlowDraftGraphCommands.updateGraph(platformUpdateScope(), draftId, graph);
    }

    private FlowDraftGraphCommands.UpdateScope platformUpdateScope() {
        return new FlowDraftGraphCommands.UpdateScope() {
            @Override
            public void saveGroups(Long draftId, List<Map<String, Object>> groups,
                                   List<Map<String, Object>> executions) {
                saveDraftGroups(draftId, groups, executions);
            }

            @Override
            public boolean saveGraph(Long draftId, List<Map<String, Object>> executions,
                                     Integer lockVersion, String displayName, String description) {
                return saveDraftGraph(draftId, executions, lockVersion, displayName, description);
            }

            @Override
            public String flowType(Long draftId) {
                return definitionRepository.getById(draftId).getFlowType();
            }

            @Override
            public List<Map<String, Object>> loadExecutions(Long draftId, String flowType) {
                return getExecutions(draftId, flowType);
            }

            @Override
            public List<Map<String, Object>> groupMaps(Long draftId) {
                return platformGroupMaps(draftId);
            }

            @Override
            public void assertGroupTopology(String flowType, List<Map<String, Object>> executions,
                                            List<Map<String, Object>> groups) {
                PlatformFlowAdministrationService.this.assertGroupTopology(flowType, executions, groups);
            }
        };
    }

    /**
     * 原子替换草稿的显式组定义。
     *
     * <p>只接受引用现有执行键的成员；成员缺失或组键重复时直接拒绝，避免写入悬挂组结构。
     * 传 null 表示不修改既有组定义，传空列表表示清空。</p>
     *
     * @param draftId    草稿定义 ID
     * @param groups     组定义快照；null 表示保持不变
     * @param executions 同一次提交的执行节点
     */
    private void saveDraftGroups(Long draftId, List<Map<String, Object>> groups,
                                 List<Map<String, Object>> executions) {
        if (groups == null) {
            return;
        }
        java.util.Set<String> knownKeys = new java.util.LinkedHashSet<String>();
        if (executions != null) {
            for (Map<String, Object> execution : executions) {
                knownKeys.add(asString(execution.get("flowNodeKey")));
            }
        }
        java.util.Set<String> seenGroupKeys = new java.util.LinkedHashSet<String>();
        List<PlatformFlowGroup> entities = new ArrayList<PlatformFlowGroup>();
        int sortNo = 0;
        for (Map<String, Object> group : groups) {
            String groupKey = asString(group.get("groupKey"));
            ArgumentAssert.isTrue(!isBlank(groupKey), "组键不能为空");
            ArgumentAssert.isTrue(seenGroupKeys.add(groupKey), "组键重复: " + groupKey);
            List<String> members = memberKeysOf(group);
            ArgumentAssert.isTrue(!members.isEmpty(), "组 " + groupKey + " 至少需要一个成员");
            for (String member : members) {
                ArgumentAssert.isTrue(knownKeys.contains(member),
                        "组 " + groupKey + " 引用了不存在的成员: " + member);
            }
            String requirement = asString(group.get("requirement"));
            ArgumentAssert.isTrue(!isBlank(requirement), "组 " + groupKey + " 缺少 requirement");
            entities.add(new PlatformFlowGroup()
                    .setFlowDefinitionId(draftId)
                    .setGroupKey(groupKey)
                    .setGroupType(isBlank(asString(group.get("type"))) ? "SUBFLOW" : asString(group.get("type")))
                    .setRequirement(requirement)
                    .setConditionEvaluatorId(asString(group.get("conditionEvaluatorId")))
                    .setParentGroupKey(asString(group.get("parentGroupKey")))
                    .setMemberFlowNodeKeys(String.join(",", members))
                    .setSortNo(sortNo++));
        }
        platformFlowGroupRepository.remove(new LambdaQueryWrapper<PlatformFlowGroup>()
                .eq(PlatformFlowGroup::getFlowDefinitionId, draftId));
        for (PlatformFlowGroup entity : entities) {
            platformFlowGroupRepository.save(entity);
        }
    }

    /**
     * 读取组的有序成员执行键。
     *
     * @param group 组定义快照
     * @return 成员执行键列表；缺失时返回空列表
     */
    @SuppressWarnings("unchecked")
    /**
     * 读取平台草稿的组定义，供内容摘要计算使用。
     *
     * @param draftId 草稿定义 ID
     * @return 组定义快照列表；无组时返回空列表
     */
    private List<Map<String, Object>> platformGroupMaps(Long draftId) {
        List<PlatformFlowGroup> groups = platformFlowGroupRepository.list(
                new LambdaQueryWrapper<PlatformFlowGroup>()
                        .eq(PlatformFlowGroup::getFlowDefinitionId, draftId)
                        .orderByAsc(PlatformFlowGroup::getSortNo));
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (PlatformFlowGroup group : groups) {
            Map<String, Object> value = new LinkedHashMap<String, Object>();
            value.put("groupKey", group.getGroupKey());
            value.put("type", group.getGroupType());
            value.put("requirement", group.getRequirement());
            value.put("conditionEvaluatorId", group.getConditionEvaluatorId());
            value.put("parentGroupKey", group.getParentGroupKey());
            value.put("memberFlowNodeKeys", splitMemberKeys(group.getMemberFlowNodeKeys()));
            result.add(value);
        }
        return result;
    }

    /**
     * 向草稿任务清单中插入一个新任务，编译系统边后返回规范化图。
     *
     * @param draftId 草稿定义 ID
     * @param command 插入命令
     * @return 保存后的草稿图
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowGraphVO insertDraftNode(Long draftId, FlowDraftNodeInsertDTO command) {
        FlowDraftNodeCommands.insert(taskRegistry, platformNodeScope(), draftId, command);
        return getDraftGraph(draftId);
    }

    /**
     * 从草稿任务清单中删除任务，编译系统边后返回规范化图。
     *
     * @param draftId     草稿定义 ID
     * @param flowNodeKey 待删除任务的稳定键
     * @param lockVersion 乐观锁版本
     * @return 保存后的草稿图
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowGraphVO removeDraftNode(Long draftId, String flowNodeKey, Integer lockVersion) {
        FlowDraftNodeCommands.remove(platformNodeScope(), draftId, flowNodeKey, lockVersion);
        return getDraftGraph(draftId);
    }

    /**
     * 更新草稿任务的条件评估器，编译系统边后返回规范化图。
     *
     * @param draftId              草稿定义 ID
     * @param flowNodeKey          目标任务稳定键
     * @param conditionEvaluatorId 新条件评估器 ID；null 表示取消条件
     * @param lockVersion          乐观锁版本
     * @return 保存后的草稿图
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowGraphVO updateDraftNodeCondition(Long draftId, String flowNodeKey,
                                                String conditionEvaluatorId, Integer lockVersion) {
        FlowDraftNodeCommands.updateCondition(platformNodeScope(), draftId, flowNodeKey,
                conditionEvaluatorId, lockVersion);
        return getDraftGraph(draftId);
    }

    private FlowDraftNodeCommands.Scope platformNodeScope() {
        return new FlowDraftNodeCommands.Scope() {
            @Override
            public FlowDraftNodeCommands.DraftMeta requireDraft(Long draftId) {
                PlatformFlowDefinition def = definitionRepository.getById(draftId);
                ArgumentAssert.notNull(def, "Flow 定义不存在");
                ArgumentAssert.isTrue("DRAFT".equals(def.getStatus()), "只有草稿可以修改 Execution");
                return new FlowDraftNodeCommands.DraftMeta(def.getFlowType(),
                        def.getDisplayName(), def.getDescription());
            }

            @Override
            public List<Map<String, Object>> loadExecutions(Long draftId, String flowType) {
                return getExecutions(draftId, flowType);
            }

            @Override
            public void persist(Long draftId, String flowType, List<Map<String, Object>> executions,
                                Integer lockVersion, String displayName, String description) {
                saveDraftGraph(draftId, executions, lockVersion, displayName, description);
            }
        };
    }

    private static List<String> interactionTypesOf(FlowTask task) {
        List<String> types = new ArrayList<>();
        if (task.descriptor() != null) {
            for (InteractionDefinition def : task.descriptor().interactionDefinitions()) {
                types.add(def.type());
            }
        }
        return types;
    }

    private static String routingSummaryOf(FlowTask task) {
        if (task.descriptor() == null || task.descriptor().routingPolicy() == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (FlowOutcome outcome : task.descriptor().outcomes()) {
            FlowRouteDirective directive = task.descriptor().routingPolicy().directiveFor(outcome);
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(outcome.value()).append("→").append(directive != null ? directive.name() : "?");
        }
        return sb.toString();
    }

    /**
     * 校验待保存的完整图，不修改草稿。
     *
     * @param draftId 草稿ID
     * @param graph   图参数
     * @return 处理结果
     */
    public FlowDraftGraphValidationResult validateDraftGraph(Long draftId, FlowDraftGraphUpdateDTO graph) {
        PlatformFlowDefinition draft = definitionRepository.getById(draftId);
        ArgumentAssert.notNull(draft, "Flow 定义不存在");
        assertCompleteGraph(graph);
        assertStableFlowNodeKeys(graph.getExecutions());
        return validateCompleteGraph(draft.getFlowType(), graph.getExecutions(),
                graph.getGroups(),
                graph.getDisplayName(), graph.getDescription());
    }

    /**
     * 预览删除或替换节点的影响；绝不修改或自动重连任何边。
     *
     * @param draftId 草稿ID
     * @param graph   图参数
     * @return 处理结果
     */
    public FlowDraftMutationPreview previewDraftGraphMutation(Long draftId, FlowDraftGraphUpdateDTO graph) {
        PlatformFlowDefinition draft = definitionRepository.getById(draftId);
        ArgumentAssert.notNull(draft, "Flow 定义不存在");
        assertCompleteGraph(graph);
        assertStableFlowNodeKeys(graph.getExecutions());
        List<Map<String, Object>> existingExecutions = getExecutions(draftId, draft.getFlowType());
        List<Map<String, Object>> existingEdges = getEdges(draftId);
        List<Map<String, Object>> proposedEdges = compileProposedEdges(draft.getFlowType(), graph.getExecutions());
        return draftImpactAnalyzer.previewCapabilities(existingExecutions,
                edgeKeys(existingEdges, existingExecutions), graph.getExecutions(),
                proposedEdges, this::capabilitiesOf);
    }

    private List<Map<String, Object>> compileProposedEdges(String flowType, List<Map<String, Object>> executions) {
        long seq = 1;
        List<Map<String, Object>> numbered = new ArrayList<>();
        for (Map<String, Object> exec : executions) {
            Map<String, Object> copy = new LinkedHashMap<>(exec);
            copy.put("id", seq++);
            numbered.add(copy);
        }
        FlowTopologyCompilationService.CompileResult compiled = topologyCompilationService.compile(flowType, numbered);
        return compiled.edges();
    }

    private boolean saveDraftGraph(Long draftId, List<Map<String, Object>> executions,
                                   Integer lockVersion,
                                   String displayName, String description) {
        PlatformFlowDefinition def = definitionRepository.getById(draftId);
        ArgumentAssert.notNull(def, "Flow 定义不存在");
        ArgumentAssert.isTrue("DRAFT".equals(def.getStatus()), "只有草稿可以修改 Execution");
        checkLockVersion(def, lockVersion);
        assertSystemRequiredTasks(def.getFlowType(), executions);
        FlowTopologyCompilationService.CompileResult requested =
                topologyCompilationService.compile(def.getFlowType(), executions);
        ArgumentAssert.isTrue(requested.valid(),
                "拓扑编译失败: " + String.join("; ", requested.diagnostics()));
        List<Map<String, Object>> orderedExecutions = orderByCompiledDependencies(executions,
                requested.orderedFlowNodeKeys());

        // 结果边引用 Execution，必须先删除边，避免草稿结构出现悬挂引用。
        edgeRepository.remove(new LambdaQueryWrapper<PlatformFlowEdge>()
                .eq(PlatformFlowEdge::getFlowDefinitionId, draftId));
        executionRepository.remove(new LambdaQueryWrapper<PlatformFlowExecution>()
                .eq(PlatformFlowExecution::getFlowDefinitionId, draftId));

        // 写入已由固定依赖编译的 Execution。
        for (Map<String, Object> exec : orderedExecutions) {
            PlatformFlowExecution entity = toExecutionEntity(exec, draftId);
            executionRepository.save(entity);
        }
        List<Map<String, Object>> persistedExecutions = getExecutions(draftId, def.getFlowType());
        // 结果边由服务端根据开发者声明的路由策略编译，不接受外部 edge 写入。
        // 提交集与持久化读回集在编译输入字段（flowNodeKey/taskId/requirement/conditionEvaluatorId）上等价，
        // 复用同一次编译产物，避免单次保存重复编译。
        List<Map<String, Object>> compiledEdges = requested.edges();
        FlowPublishValidator.ValidationResult validation = publishValidator.validate(
                def.getFlowType(), persistedExecutions, compiledEdges);
        ArgumentAssert.isTrue(validation.isValid(),
                "校验失败: " + String.join("; ", validation.getErrors()));
        saveEdges(draftId, compiledEdges);

        // 更新 content_hash 和 lock_version
        String hash = hashCalculator.calculate(def.getFlowType(), displayName,
                description, persistedExecutions, getEdges(draftId), platformGroupMaps(draftId));
        LambdaUpdateWrapper<PlatformFlowDefinition> update = new LambdaUpdateWrapper<PlatformFlowDefinition>()
                .eq(PlatformFlowDefinition::getId, draftId)
                .eq(PlatformFlowDefinition::getLockVersion, lockVersion)
                .set(PlatformFlowDefinition::getContentHash, hash)
                .set(PlatformFlowDefinition::getLockVersion, lockVersion + 1);
        update.set(PlatformFlowDefinition::getDisplayName, displayName)
                .set(PlatformFlowDefinition::getDescription, description);
        ArgumentAssert.isTrue(definitionRepository.update(update), "乐观锁冲突，请重新获取草稿");

        return true;
    }

    /**
     * 校验草稿。
     *
     * @param draftId 草稿ID
     * @return 处理结果
     */
    public FlowPublishValidator.ValidationResult validateDraft(Long draftId) {
        PlatformFlowDefinition draft = definitionRepository.getById(draftId);
        ArgumentAssert.notNull(draft, "Flow 定义不存在");
        List<Map<String, Object>> executions = getExecutions(draftId, draft.getFlowType());
        return publishValidator.validate(draft.getFlowType(), executions, getEdges(draftId));
    }

    /**
     * 删除未发布的草稿及其 Execution 步骤。
     *
     * @param draftId 草稿ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDraft(Long draftId) {
        PlatformFlowDefinition draft = definitionRepository.getById(draftId);
        ArgumentAssert.notNull(draft, "Flow 定义不存在");
        ArgumentAssert.isTrue("DRAFT".equals(draft.getStatus()), "只有草稿可以删除");

        edgeRepository.remove(new LambdaQueryWrapper<PlatformFlowEdge>()
                .eq(PlatformFlowEdge::getFlowDefinitionId, draftId));
        executionRepository.remove(new LambdaQueryWrapper<PlatformFlowExecution>()
                .eq(PlatformFlowExecution::getFlowDefinitionId, draftId));
        return definitionRepository.removeById(draftId);
    }

    /**
     * 发布草稿：原子切换当前发布版本。
     *
     * <p>事务内完成：
     * <ol>
     *   <li>重新校验</li>
     *   <li>旧 PUBLISHED -> RETIRED</li>
     *   <li>草稿 -> PUBLISHED</li>
     * </ol></p>
     *
     * @param draftId     草稿ID
     * @param lockVersion lock版本参数
     * @return 键值对结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publishDraft(Long draftId, Integer lockVersion) {
        return FlowPublishCommands.publish(platformPublishScope(),
                new FlowValidationPipeline(topologyCompilationService, publishValidator),
                hashCalculator, draftId, lockVersion);
    }

    private FlowPublishCommands.Scope<PlatformFlowDefinition> platformPublishScope() {
        return new FlowPublishCommands.Scope<PlatformFlowDefinition>() {
            @Override
            public PlatformFlowDefinition requireDraft(Long draftId, Integer lockVersion) {
                PlatformFlowDefinition draft = definitionRepository.getById(draftId);
                ArgumentAssert.notNull(draft, "Flow 定义不存在");
                ArgumentAssert.isTrue("DRAFT".equals(draft.getStatus()), "只有草稿可以发布");
                checkLockVersion(draft, lockVersion);
                return draft;
            }

            @Override
            public String flowType(PlatformFlowDefinition draft) {
                return draft.getFlowType();
            }

            @Override
            public String displayName(PlatformFlowDefinition draft) {
                return draft.getDisplayName();
            }

            @Override
            public String description(PlatformFlowDefinition draft) {
                return draft.getDescription();
            }

            @Override
            public List<Map<String, Object>> loadExecutions(Long draftId, String flowType) {
                return getExecutions(draftId, flowType);
            }

            @Override
            public List<Map<String, Object>> loadEdges(Long draftId) {
                return getEdges(draftId);
            }

            @Override
            public List<Map<String, Object>> groupMaps(Long draftId) {
                return platformGroupMaps(draftId);
            }

            @Override
            public Integer retireOld(PlatformFlowDefinition draft) {
                PlatformFlowDefinition oldPublished = getCurrentPublished(draft.getFlowType());
                if (oldPublished == null || oldPublished.getId().equals(draft.getId())) {
                    return null;
                }
                definitionRepository.update(new LambdaUpdateWrapper<PlatformFlowDefinition>()
                        .eq(PlatformFlowDefinition::getId, oldPublished.getId())
                        .set(PlatformFlowDefinition::getStatus, "RETIRED")
                        .set(PlatformFlowDefinition::getCurrentPublished, null));
                return oldPublished.getVersion();
            }

            @Override
            public void publishNew(PlatformFlowDefinition draft, Integer lockVersion, String contentHash, LocalDateTime now) {
                definitionRepository.update(new LambdaUpdateWrapper<PlatformFlowDefinition>()
                        .eq(PlatformFlowDefinition::getId, draft.getId())
                        .eq(PlatformFlowDefinition::getLockVersion, lockVersion)
                        .set(PlatformFlowDefinition::getStatus, "PUBLISHED")
                        .set(PlatformFlowDefinition::getEnabled, true)
                        .set(PlatformFlowDefinition::getCurrentPublished, true)
                        .set(PlatformFlowDefinition::getContentHash, contentHash)
                        .set(PlatformFlowDefinition::getPublishedAt, now)
                        .set(PlatformFlowDefinition::getLockVersion, lockVersion + 1));
                draft.setStatus("PUBLISHED");
                draft.setContentHash(contentHash);
                draft.setPublishedAt(now);
            }

            @Override
            public void afterPublish(PlatformFlowDefinition draft, String contentHash, Integer oldVersion, LocalDateTime now) {
                eventOutboxPublisher.publish(FlowEventType.PLATFORM_FLOW_PUBLISHED,
                        null,
                        draft.getFlowKey(),
                        FlowEventOutboxPublisher.payload(
                                "flowKey", draft.getFlowKey(),
                                "flowType", draft.getFlowType(),
                                "version", draft.getVersion(),
                                "contentHash", contentHash,
                                "publishedAt", now.toString()));
                flowPublicationSecurityAuditPublisher.publish(FlowSecurityAuditContext.published(
                        draft.getFlowKey(), draft.getFlowType(), draft.getVersion(), contentHash,
                        oldVersion, null,
                        currentSubjectProvider.currentSubjectId(), AuthorizationServerCorrelation.current()));
                metricsRecorder.recordPublish("platform", draft.getFlowType(), "SUCCESS");
            }

            @Override
            public Map<String, Object> versionInfo(PlatformFlowDefinition draft, String contentHash, LocalDateTime now) {
                return toVersionInfo(draft);
            }
        };
    }

    /**
     * 退役非当前版本。
     *
     * @param flowKey 流程键参数
     * @param version 版本号
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean retireVersion(String flowKey, Integer version) {
        PlatformFlowDefinition def = definitionRepository.getOne(
                new LambdaQueryWrapper<PlatformFlowDefinition>()
                        .eq(PlatformFlowDefinition::getFlowKey, flowKey)
                        .eq(PlatformFlowDefinition::getVersion, version));
        ArgumentAssert.notNull(def, "Flow 定义不存在");
        ArgumentAssert.isTrue(!"PUBLISHED".equals(def.getStatus()),
                "不能直接退役当前发布版本，请先发布新版本");

        eventOutboxPublisher.publish(FlowEventType.PLATFORM_FLOW_RETIRED,
                null,
                flowKey,
                FlowEventOutboxPublisher.payload(
                        "flowKey", flowKey,
                        "version", version));

        return definitionRepository.update(new LambdaUpdateWrapper<PlatformFlowDefinition>()
                .eq(PlatformFlowDefinition::getId, def.getId())
                .set(PlatformFlowDefinition::getStatus, "RETIRED")
                .set(PlatformFlowDefinition::getCurrentPublished, null));
    }

    /**
     * 获取当前已发布版本。
     *
     * @param flowType 流程类型参数
     * @return 处理结果
     */
    public PlatformFlowDefinition getCurrentPublished(String flowType) {
        return definitionRepository.getOne(new LambdaQueryWrapper<PlatformFlowDefinition>()
                .eq(PlatformFlowDefinition::getFlowType, flowType)
                .eq(PlatformFlowDefinition::getStatus, "PUBLISHED")
                .eq(PlatformFlowDefinition::getCurrentPublished, true));
    }

    /**
     * 获取版本历史。
     *
     * @param flowKey 流程键参数
     * @return 结果列表，无匹配记录时为空
     */
    public List<PlatformFlowVersionVO> getVersionHistory(String flowKey) {
        List<PlatformFlowDefinition> versions = definitionRepository.list(
                new LambdaQueryWrapper<PlatformFlowDefinition>()
                        .eq(PlatformFlowDefinition::getFlowKey, flowKey)
                        .orderByDesc(PlatformFlowDefinition::getVersion));
        return versions.stream().map(this::toPlatformFlowVersion).collect(Collectors.toList());
    }

    // ==================== 私有辅助方法 ====================

    private PlatformFlowDefinition getCurrentPublishedByKey(String flowKey) {
        return definitionRepository.getOne(new LambdaQueryWrapper<PlatformFlowDefinition>()
                .eq(PlatformFlowDefinition::getFlowKey, flowKey)
                .eq(PlatformFlowDefinition::getStatus, "PUBLISHED")
                .eq(PlatformFlowDefinition::getCurrentPublished, true)
                .eq(PlatformFlowDefinition::getEnabled, true));
    }

    private int getNextVersion(String flowKey, String flowType) {
        if (flowKey == null) {
            return 1;
        }
        List<PlatformFlowDefinition> existing = definitionRepository.list(
                new LambdaQueryWrapper<PlatformFlowDefinition>()
                        .eq(PlatformFlowDefinition::getFlowKey, flowKey));
        return existing.stream()
                .mapToInt(PlatformFlowDefinition::getVersion)
                .max()
                .orElse(0) + 1;
    }

    private String deriveFlowKey(String flowType) {
        return flowType + "-default";
    }

    private void copyExecutionsAndEdges(Long sourceDefId, Long targetDefId) {
        List<PlatformFlowExecution> source = executionRepository.list(
                new LambdaQueryWrapper<PlatformFlowExecution>()
                        .eq(PlatformFlowExecution::getFlowDefinitionId, sourceDefId)
                        .orderByAsc(PlatformFlowExecution::getId));
        Map<Long, Long> executionIdMap = new LinkedHashMap<>();
        for (PlatformFlowExecution exec : source) {
            PlatformFlowExecution copy = new PlatformFlowExecution()
                    .setFlowDefinitionId(targetDefId)
                    .setFlowNodeKey(exec.getFlowNodeKey())
                    .setTaskId(exec.getTaskId())
                    .setRequirement(exec.getRequirement())
                    .setConditionEvaluatorId(exec.getConditionEvaluatorId())
                    .setConfig(exec.getConfig());
            executionRepository.save(copy);
            executionIdMap.put(exec.getId(), copy.getId());
        }
        List<PlatformFlowEdge> sourceEdges = edgeRepository.list(new LambdaQueryWrapper<PlatformFlowEdge>()
                .eq(PlatformFlowEdge::getFlowDefinitionId, sourceDefId)
                .orderByAsc(PlatformFlowEdge::getSortNo));
        for (PlatformFlowEdge edge : sourceEdges) {
            edgeRepository.save(new PlatformFlowEdge()
                    .setFlowDefinitionId(targetDefId)
                    .setSourceFlowNodeKey(edge.getSourceFlowNodeKey())
                    .setTargetFlowNodeKey(edge.getTargetFlowNodeKey())
                    .setRouteDirective(edge.getRouteDirective())
                    .setSystemManaged(edge.getSystemManaged())
                    .setOutcome(edge.getOutcome())
                    .setLabel(edge.getLabel()).setSortNo(edge.getSortNo()));
        }
    }

    private List<Map<String, Object>> getEdges(Long definitionId) {
        List<PlatformFlowEdge> edges = edgeRepository.list(new LambdaQueryWrapper<PlatformFlowEdge>()
                .eq(PlatformFlowEdge::getFlowDefinitionId, definitionId)
                .orderByAsc(PlatformFlowEdge::getSortNo));
        List<Map<String, Object>> result = new ArrayList<>(edges.size());
        for (PlatformFlowEdge edge : edges) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("id", edge.getId());
            value.put("sourceFlowNodeKey", edge.getSourceFlowNodeKey());
            value.put("targetFlowNodeKey", edge.getTargetFlowNodeKey());
            value.put("routeDirective", edge.getRouteDirective());
            value.put("systemManaged", edge.getSystemManaged());
            value.put("outcome", edge.getOutcome());
            value.put("label", edge.getLabel());
            value.put("sortNo", edge.getSortNo());
            result.add(value);
        }
        return result;
    }

    private void saveEdges(Long definitionId, List<Map<String, Object>> edges) {
        if (edges == null) {
            return;
        }
        int sortNo = 10;
        for (Map<String, Object> edge : edges) {
            PlatformFlowEdge entity = new PlatformFlowEdge().setFlowDefinitionId(definitionId)
                    .setSourceFlowNodeKey(asString(edge.get("sourceFlowNodeKey")))
                    .setTargetFlowNodeKey(asString(edge.get("targetFlowNodeKey")))
                    .setRouteDirective(asString(edge.get("routeDirective")))
                    .setSystemManaged(Boolean.TRUE.equals(edge.get("systemManaged")))
                    .setOutcome(asString(edge.get("outcome")))
                    .setLabel(asString(edge.get("label"))).setSortNo(toInt(edge.get("sortNo")));
            if (entity.getSortNo() == null || entity.getSortNo() == 0) {
                entity.setSortNo(sortNo);
                sortNo += 10;
            }
            edgeRepository.save(entity);
        }
    }

    private List<Map<String, Object>> getExecutions(Long defId, String flowType) {
        List<PlatformFlowExecution> execs = executionRepository.list(
                new LambdaQueryWrapper<PlatformFlowExecution>()
                        .eq(PlatformFlowExecution::getFlowDefinitionId, defId)
                        .orderByAsc(PlatformFlowExecution::getId));
        List<Map<String, Object>> result = new ArrayList<>(execs.size());
        for (PlatformFlowExecution e : execs) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("flowNodeKey", e.getFlowNodeKey());
            m.put("taskId", e.getTaskId());
            m.put("taskDisplayName", displayNameOf(taskRegistry.find(e.getTaskId()), e.getTaskId()));
            m.put("systemRequired", isSystemRequired(flowType, e.getTaskId()));
            m.put("requirement", e.getRequirement());
            m.put("conditionEvaluatorId", e.getConditionEvaluatorId());
            if (e.getConfig() != null && !e.getConfig().isEmpty()) {
                m.put("config", JsonUtils.getJson().toJavaObject(e.getConfig(), Object.class));
            } else {
                m.put("config", null);
            }
            result.add(m);
        }
        return result;
    }

    private void assertSystemRequiredTasks(String flowType, List<Map<String, Object>> executions) {
        List<String> errors = publishValidator.validateSystemRequiredTasks(flowType, executions);
        ArgumentAssert.isTrue(errors.isEmpty(), "校验失败: " + String.join("; ", errors));
    }

    /**
     * 按框架组规则校验草稿/发布单元的组定义。
     *
     * <p>复用 {@code FlowTopologyValidator} 的组语义（组键唯一、成员存在、同组任务唯一、
     * 组内不得混用执行要求、条件只挂组级、ALTERNATIVE 必须归组），宿主不再自行实现。</p>
     *
     * @param flowType   Flow 类型
     * @param executions 已持久化的执行节点
     * @param groups     组定义快照
     */
    private void assertGroupTopology(String flowType, List<Map<String, Object>> executions,
                                     List<Map<String, Object>> groups) {
        if (groups == null || groups.isEmpty()) {
            return;
        }
        FlowTopologyCompilationService.CompileResult compiled =
                topologyCompilationService.compile(flowType, executions, groups);
        ArgumentAssert.isTrue(compiled.valid(),
                "组校验失败: " + String.join("; ", compiled.diagnostics()));
    }

    private FlowDraftGraphValidationResult validateCompleteGraph(String flowType,
                                                                 List<Map<String, Object>> executions,
                                                                 List<Map<String, Object>> groups,
                                                                 String displayName, String description) {
        List<Map<String, Object>> executableNodes = new ArrayList<>();
        long id = 1L;
        for (Map<String, Object> execution : executions) {
            Map<String, Object> value = new LinkedHashMap<>(execution);
            value.put("id", id++);
            executableNodes.add(value);
        }
        FlowValidationPipeline.Result pipeline =
                new FlowValidationPipeline(topologyCompilationService, publishValidator)
                        .validateSubmitted(flowType, executableNodes, groups);
        FlowPublishValidator.ValidationResult validation = pipeline.validation();
        FlowTopologyCompilationService.CompileResult topology = pipeline.topology();
        FlowDraftGraphValidationResult result = new FlowDraftGraphValidationResult();
        result.setValid(validation.isValid() && topology.valid());
        result.setErrors(new ArrayList<String>(validation.getErrors()));
        if (!topology.valid()) {
            result.getErrors().addAll(topology.diagnostics());
        }
        result.setWarnings(new ArrayList<String>(validation.getWarnings()));
        return result;
    }

    /**
     * 解析任务声明的 outcome 值集合，供替换影响预检比较旧/新能力差异。
     */
    private TaskCapabilities capabilitiesOf(String taskId) {
        if (isBlank(taskId)) {
            return null;
        }
        FlowTask task = taskRegistry.find(taskId);
        if (task == null || task.descriptor() == null) {
            return null;
        }
        Set<String> outcomes = new LinkedHashSet<String>();
        for (FlowOutcome outcome : task.descriptor().outcomes()) {
            outcomes.add(outcome.value());
        }
        Set<String> interactions = new LinkedHashSet<String>();
        for (InteractionDefinition definition : task.descriptor().interactionDefinitions()) {
            interactions.add(definition.type());
        }
        return new TaskCapabilities(outcomes, interactions, task.descriptor().evaluatorIds());
    }

    private boolean isSystemRequired(String flowType, String taskId) {
        try {
            return taskRegistry.isRequiredTask(FlowType.fromValue(flowType), taskId);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private PlatformFlowExecution toExecutionEntity(Map<String, Object> exec, Long defId) {
        PlatformFlowExecution entity = new PlatformFlowExecution()
                .setFlowDefinitionId(defId)
                .setTaskId(asString(exec.get("taskId")))
                .setRequirement(asString(exec.get("requirement")));
        String flowNodeKey = asString(exec.get("flowNodeKey"));
        entity.setFlowNodeKey(isBlank(flowNodeKey) ? java.util.UUID.randomUUID().toString().replace("-", "") : flowNodeKey);
        String cond = asString(exec.get("conditionEvaluatorId"));
        entity.setConditionEvaluatorId(isBlank(cond) ? null : cond);
        Object config = exec.get("config");
        entity.setConfig(config != null ? JsonUtils.getJson().toJson(config) : null);
        // 草稿整体替换保留已有步骤 ID，才能让同次提交的结果边继续引用对应步骤。
        Long id = toLong(exec.get("id"));
        if (id != null) {
            entity.setId(id);
        }
        return entity;
    }

    private void checkLockVersion(PlatformFlowDefinition def, Integer lockVersion) {
        if (lockVersion != null) {
            ArgumentAssert.isTrue(lockVersion.equals(def.getLockVersion()),
                    "乐观锁冲突，请重新获取草稿");
        }
    }

    private Map<String, Object> toVersionInfo(PlatformFlowDefinition def) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", def.getId());
        m.put("flowKey", def.getFlowKey());
        m.put("flowType", def.getFlowType());
        m.put("version", def.getVersion());
        m.put("status", def.getStatus());
        m.put("statusName", flowStatusName(def.getStatus()));
        m.put("enabled", def.getEnabled());
        m.put("displayName", def.getDisplayName());
        m.put("description", def.getDescription());
        m.put("contentHash", def.getContentHash());
        m.put("lockVersion", def.getLockVersion());
        m.put("publishedAt", def.getPublishedAt());
        return m;
    }

    private PlatformFlowListVO newPlatformFlowList(String flowType) {
        return new PlatformFlowListVO()
                .setFlowType(flowType)
                .setFlowTypeName(flowTypeName(flowType));
    }

    private PlatformFlowVersionVO toPlatformFlowVersion(PlatformFlowDefinition def) {
        return new PlatformFlowVersionVO()
                .setId(def.getId())
                .setFlowKey(def.getFlowKey())
                .setFlowType(def.getFlowType())
                .setVersion(def.getVersion())
                .setStatus(def.getStatus())
                .setStatusName(flowStatusName(def.getStatus()))
                .setEnabled(def.getEnabled())
                .setDisplayName(def.getDisplayName())
                .setDescription(def.getDescription())
                .setContentHash(def.getContentHash())
                .setLockVersion(def.getLockVersion())
                .setPublishedAt(def.getPublishedAt());
    }

    private static String flowTypeName(String flowType) {
        try {
            switch (FlowType.fromValue(flowType)) {
                case BROWSER:
                    return "浏览器授权登录";
                case DIRECT_GRANT:
                    return "直接授权";
                case OAUTH2_CLIENT_LOGIN:
                    return "OAuth2 客户端登录";
                case OIDC_CLIENT_LOGIN:
                    return "OIDC 客户端登录";
                case SOCIAL_LOGIN:
                    return "社交登录";
                default:
                    return flowType;
            }
        } catch (IllegalArgumentException ex) {
            return flowType;
        }
    }

    private static String flowStatusName(String status) {
        if ("PUBLISHED".equals(status)) {
            return "已发布";
        }
        if ("DRAFT".equals(status)) {
            return "草稿";
        }
        if ("RETIRED".equals(status)) {
            return "已退役";
        }
        return status;
    }

    private static String displayNameOf(FlowTask task) {
        return displayNameOf(task, task == null ? null : task.id());
    }

    private static String displayNameOf(FlowTask task, String fallback) {
        if (task == null || isBlank(task.displayName())) {
            return fallback;
        }
        return task.displayName();
    }

    private static String displayNameOf(ConditionEvaluator evaluator) {
        if (evaluator == null || isBlank(evaluator.displayName())) {
            return evaluator == null ? null : evaluator.id();
        }
        return evaluator.displayName();
    }

}
