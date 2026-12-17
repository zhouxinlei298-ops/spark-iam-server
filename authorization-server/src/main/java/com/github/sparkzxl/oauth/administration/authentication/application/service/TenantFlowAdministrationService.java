package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.flow.graph.FlowOutcome;
import com.github.sparkzxl.iam.flow.graph.InteractionDefinition;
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
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowDraftReadCommands;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowContentHashCalculator;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowDraftGraphCommands;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowDraftImpactAnalyzer;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowDraftNodeCommands;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowEventOutboxPublisher;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowGraphQueryService;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowMetricsRecorder;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowPublishCommands;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowPublishValidator;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowTopologyCompilationService;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowValidationPipeline;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphValidationResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftMutationPreview;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftNodeInsertDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventType;
import com.github.sparkzxl.oauth.administration.platform.application.model.TaskCapabilities;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowGroupRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowSelectionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowEdge;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowEdge;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowExecution;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowGroup;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.FlowSecurityAuditContext;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.FlowPublicationSecurityAuditPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.github.sparkzxl.oauth.administration.platform.application.service.FlowDraftGraphSupport.*;

/**
 * 租户自定义 Flow 管理服务。
 *
 * <p>实现写时复制、发布、恢复默认和差异比较：
 * <ul>
 *   <li>首次自定义时从平台默认已发布版本创建租户草稿（copy-on-write）</li>
 *   <li>发布草稿时原子切换选择状态为 CUSTOM</li>
 *   <li>恢复默认切回 INHERIT_DEFAULT，保留历史版本</li>
 *   <li>差异比较显示租户版本与平台默认的差异</li>
 * </ul>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantFlowAdministrationService {

    private final TenantFlowDefinitionRepository tenantDefinitionRepository;
    private final TenantFlowExecutionRepository tenantExecutionRepository;
    private final TenantFlowEdgeRepository tenantEdgeRepository;
    private final TenantFlowGroupRepository tenantFlowGroupRepository;
    private final TenantFlowSelectionRepository selectionRepository;
    private final PlatformFlowDefinitionRepository platformDefinitionRepository;
    private final PlatformFlowExecutionRepository platformExecutionRepository;
    private final PlatformFlowEdgeRepository platformEdgeRepository;
    private final FlowContentHashCalculator hashCalculator;
    private final FlowPublishValidator publishValidator;
    private final FlowEventOutboxPublisher eventOutboxPublisher;
    private final FlowPublicationSecurityAuditPublisher flowPublicationSecurityAuditPublisher;
    private final FlowMetricsRecorder metricsRecorder;
    private final FlowTaskRegistry taskRegistry;
    private final FlowGraphQueryService flowGraphQueryService;
    private final FlowTopologyCompilationService topologyCompilationService;
    private final FlowDraftImpactAnalyzer draftImpactAnalyzer;
    private final CurrentTenantProvider currentTenantProvider;
    private final CurrentSubjectProvider currentSubjectProvider;

    /**
     * 解析租户当前生效图。请求参数只能与服务端租户上下文相同；校验必须发生在任何仓储读取之前。
     *
     * @param tenantId 租户ID
     * @param flowType 流程类型参数
     * @return 处理结果
     */
    public com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO getResolvedGraph(String tenantId,
                                                                                                   String flowType) {
        String contextTenantId = currentTenantProvider.currentTenantId();
        flowGraphQueryService.assertTenantContext(tenantId, contextTenantId);
        return flowGraphQueryService.resolvedTenantGraph(contextTenantId, flowType);
    }

    /**
     * 查询草稿图时仍以请求上下文作为唯一租户身份来源。
     *
     * @param draftId 草稿ID
     * @return 处理结果
     */
    public com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO getDraftGraph(Long draftId) {
        String contextTenantId = currentTenantProvider.currentTenantId();
        flowGraphQueryService.assertTenantContext(contextTenantId, contextTenantId);
        return flowGraphQueryService.tenantDraftGraph(contextTenantId, draftId);
    }

    /**
     * 查看租户所有 FlowType 的选择状态。
     *
     * @param tenantId 租户ID
     * @return 结果列表，无匹配记录时为空
     */
    public List<Map<String, Object>> getSelections(String tenantId) {
        List<TenantFlowSelection> selections = selectionRepository.list(
                new LambdaQueryWrapper<TenantFlowSelection>()
                        .eq(TenantFlowSelection::getTenantId, tenantId)
                        .orderByAsc(TenantFlowSelection::getFlowType));
        return selections.stream().map(sel -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", sel.getId());
            m.put("tenantId", sel.getTenantId());
            m.put("flowType", sel.getFlowType());
            m.put("selectionMode", sel.getSelectionMode());
            m.put("customFlowKey", sel.getCustomFlowKey());
            m.put("lockVersion", sel.getLockVersion());
            m.put("changedAt", sel.getChangedAt());
            return m;
        }).collect(Collectors.toList());
    }

    /**
     * 查询当前租户尚未发布的 Flow 草稿，供租户管理页恢复编辑入口。
     *
     * @param tenantId 租户ID
     * @return 结果列表，无匹配记录时为空
     */
    public List<Map<String, Object>> getDrafts(String tenantId) {
        return tenantDefinitionRepository.list(
                        new LambdaQueryWrapper<TenantFlowDefinition>()
                                .eq(TenantFlowDefinition::getTenantId, tenantId)
                                .eq(TenantFlowDefinition::getStatus, "DRAFT")
                                .orderByAsc(TenantFlowDefinition::getFlowType)
                                .orderByDesc(TenantFlowDefinition::getVersion))
                .stream()
                .map(this::toTenantVersionInfo)
                .collect(Collectors.toList());
    }

    /**
     * 首次自定义：从当前平台默认已发布版本写时复制租户草稿。
     *
     * <p>租户在未发布前线上仍继承默认；发布后才切换为 CUSTOM。</p>
     *
     * @param tenantId 租户 ID
     * @param flowType Flow 类型
     * @return 新建的租户草稿信息
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> customize(String tenantId, String flowType) {
        // 检查是否已有草稿
        TenantFlowDefinition existingDraft = tenantDefinitionRepository.getOne(
                new LambdaQueryWrapper<TenantFlowDefinition>()
                        .eq(TenantFlowDefinition::getTenantId, tenantId)
                        .eq(TenantFlowDefinition::getFlowType, flowType)
                        .eq(TenantFlowDefinition::getStatus, "DRAFT"));
        if (existingDraft != null) {
            return toTenantVersionInfo(existingDraft);
        }

        // 获取平台当前已发布版本
        PlatformFlowDefinition platformDefault = platformDefinitionRepository.getOne(
                new LambdaQueryWrapper<PlatformFlowDefinition>()
                        .eq(PlatformFlowDefinition::getFlowType, flowType)
                        .eq(PlatformFlowDefinition::getStatus, "PUBLISHED")
                        .eq(PlatformFlowDefinition::getCurrentPublished, true)
                        .eq(PlatformFlowDefinition::getEnabled, true));
        ArgumentAssert.notNull(platformDefault, "平台默认 Flow [%s] 不存在或未发布", flowType);

        // 计算租户 flow_key 和版本
        String tenantFlowKey = deriveTenantFlowKey(tenantId, flowType);
        int nextVersion = getNextTenantVersion(tenantId, tenantFlowKey);

        // 创建租户草稿
        TenantFlowDefinition draft = new TenantFlowDefinition()
                .setTenantId(tenantId)
                .setFlowKey(tenantFlowKey)
                .setFlowType(flowType)
                .setVersion(nextVersion)
                .setStatus("DRAFT")
                .setEnabled(true)
                .setDerivedFromDefaultKey(platformDefault.getFlowKey())
                .setDerivedFromDefaultVersion(platformDefault.getVersion())
                .setDisplayName(platformDefault.getDisplayName())
                .setDescription(platformDefault.getDescription())
                .setLockVersion(0);
        tenantDefinitionRepository.save(draft);

        // 从平台默认复制 Execution
        copyPlatformExecutionsAndEdges(platformDefault.getId(), draft);

        return toTenantVersionInfo(draft);
    }

    /**
     * 获取租户草稿图聚合（元数据、Execution 节点和结果边）。
     *
     * @param draftId 草稿ID
     * @return 键值对结果
     */
    public Map<String, Object> getDraft(Long draftId) {
        return FlowDraftReadCommands.draft(new FlowDraftReadCommands.Scope<TenantFlowDefinition>() {
            @Override
            public TenantFlowDefinition requireDraft(Long draftId) {
                TenantFlowDefinition def = tenantDefinitionRepository.getById(draftId);
                ArgumentAssert.notNull(def, "租户Flow定义不存在");
                return def;
            }

            @Override
            public String flowType(TenantFlowDefinition draft) {
                return draft.getFlowType();
            }

            @Override
            public Map<String, Object> versionInfo(TenantFlowDefinition draft) {
                return toTenantVersionInfo(draft);
            }

            @Override
            public List<Map<String, Object>> loadExecutions(Long draftId, String flowType) {
                return getTenantExecutions(draftId);
            }

            @Override
            public List<Map<String, Object>> loadEdges(Long draftId) {
                return getTenantEdges(draftId);
            }
        }, draftId);
    }

    /**
     * 原子保存租户草稿元数据、节点、边和场景引用声明。
     *
     * @param draftId 草稿ID
     * @param graph   图参数
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDraftGraph(Long draftId, FlowDraftGraphUpdateDTO graph) {
        return FlowDraftGraphCommands.updateGraph(tenantUpdateScope(), draftId, graph);
    }

    private FlowDraftGraphCommands.UpdateScope tenantUpdateScope() {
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
                return tenantDefinitionRepository.getById(draftId).getFlowType();
            }

            @Override
            public List<Map<String, Object>> loadExecutions(Long draftId, String flowType) {
                return getTenantExecutions(draftId);
            }

            @Override
            public List<Map<String, Object>> groupMaps(Long draftId) {
                return tenantGroupMaps(draftId);
            }

            @Override
            public void assertGroupTopology(String flowType, List<Map<String, Object>> executions,
                                            List<Map<String, Object>> groups) {
                TenantFlowAdministrationService.this.assertGroupTopology(flowType, executions, groups);
            }
        };
    }

    /**
     * 原子替换租户草稿的显式组定义。
     *
     * <p>只接受引用现有执行键的成员；成员缺失或组键重复时直接拒绝，避免写入悬挂组结构。
     * 传 null 表示不修改既有组定义，传空列表表示清空。</p>
     *
     * @param draftId    租户草稿定义 ID
     * @param groups     组定义快照；null 表示保持不变
     * @param executions 同一次提交的执行节点
     */
    private void saveDraftGroups(Long draftId, List<Map<String, Object>> groups,
                                 List<Map<String, Object>> executions) {
        if (groups == null) {
            return;
        }
        TenantFlowDefinition draft = tenantDefinitionRepository.getById(draftId);
        ArgumentAssert.notNull(draft, "租户Flow定义不存在");
        java.util.Set<String> knownKeys = new java.util.LinkedHashSet<String>();
        if (executions != null) {
            for (Map<String, Object> execution : executions) {
                knownKeys.add(asString(execution.get("flowNodeKey")));
            }
        }
        java.util.Set<String> seenGroupKeys = new java.util.LinkedHashSet<String>();
        List<TenantFlowGroup> entities = new ArrayList<TenantFlowGroup>();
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
            entities.add(new TenantFlowGroup()
                    .setFlowDefinitionId(draftId)
                    .setTenantId(draft.getTenantId())
                    .setGroupKey(groupKey)
                    .setGroupType(isBlank(asString(group.get("type"))) ? "SUBFLOW" : asString(group.get("type")))
                    .setRequirement(requirement)
                    .setConditionEvaluatorId(asString(group.get("conditionEvaluatorId")))
                    .setParentGroupKey(asString(group.get("parentGroupKey")))
                    .setMemberFlowNodeKeys(String.join(",", members))
                    .setSortNo(sortNo++));
        }
        tenantFlowGroupRepository.remove(new LambdaQueryWrapper<TenantFlowGroup>()
                .eq(TenantFlowGroup::getFlowDefinitionId, draftId));
        for (TenantFlowGroup entity : entities) {
            tenantFlowGroupRepository.save(entity);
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
     * 读取租户草稿的组定义，供内容摘要计算使用。
     *
     * @param draftId 租户草稿定义 ID
     * @return 组定义快照列表；无组时返回空列表
     */
    private List<Map<String, Object>> tenantGroupMaps(Long draftId) {
        List<TenantFlowGroup> groups = tenantFlowGroupRepository.list(
                new LambdaQueryWrapper<TenantFlowGroup>()
                        .eq(TenantFlowGroup::getFlowDefinitionId, draftId)
                        .orderByAsc(TenantFlowGroup::getSortNo));
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (TenantFlowGroup group : groups) {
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
     * 向租户草稿任务清单中插入一个新任务，编译系统边后返回规范化图。
     *
     * @param draftId 租户草稿定义 ID
     * @param command 插入命令
     * @return 保存后的草稿图
     */
    @Transactional(rollbackFor = Exception.class)
    public com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO insertDraftNode(
            Long draftId, FlowDraftNodeInsertDTO command) {
        FlowDraftNodeCommands.insert(taskRegistry, tenantNodeScope(), draftId, command);
        return getDraftGraph(draftId);
    }

    /**
     * 从租户草稿任务清单中删除任务，编译系统边后返回规范化图。
     *
     * @param draftId     租户草稿定义 ID
     * @param flowNodeKey 待删除任务的稳定键
     * @param lockVersion 乐观锁版本
     * @return 保存后的草稿图
     */
    @Transactional(rollbackFor = Exception.class)
    public com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO removeDraftNode(
            Long draftId, String flowNodeKey, Integer lockVersion) {
        FlowDraftNodeCommands.remove(tenantNodeScope(), draftId, flowNodeKey, lockVersion);
        return getDraftGraph(draftId);
    }

    /**
     * 更新租户草稿任务的条件评估器，编译系统边后返回规范化图。
     *
     * @param draftId              租户草稿定义 ID
     * @param flowNodeKey          目标任务稳定键
     * @param conditionEvaluatorId 新条件评估器 ID；null 表示取消条件
     * @param lockVersion          乐观锁版本
     * @return 保存后的草稿图
     */
    @Transactional(rollbackFor = Exception.class)
    public com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO updateDraftNodeCondition(
            Long draftId, String flowNodeKey, String conditionEvaluatorId, Integer lockVersion) {
        FlowDraftNodeCommands.updateCondition(tenantNodeScope(), draftId, flowNodeKey,
                conditionEvaluatorId, lockVersion);
        return getDraftGraph(draftId);
    }

    private FlowDraftNodeCommands.Scope tenantNodeScope() {
        return new FlowDraftNodeCommands.Scope() {
            @Override
            public FlowDraftNodeCommands.DraftMeta requireDraft(Long draftId) {
                TenantFlowDefinition def = tenantDefinitionRepository.getById(draftId);
                ArgumentAssert.notNull(def, "租户Flow定义不存在");
                ArgumentAssert.isTrue("DRAFT".equals(def.getStatus()), "只有草稿可以修改 Execution");
                return new FlowDraftNodeCommands.DraftMeta(def.getFlowType(),
                        def.getDisplayName(), def.getDescription());
            }

            @Override
            public List<Map<String, Object>> loadExecutions(Long draftId, String flowType) {
                return getTenantExecutions(draftId);
            }

            @Override
            public void persist(Long draftId, String flowType, List<Map<String, Object>> executions,
                                Integer lockVersion, String displayName, String description) {
                saveDraftGraph(draftId, executions, lockVersion, displayName, description);
            }
        };
    }

    /**
     * 校验待保存的租户完整图，不修改草稿。
     *
     * @param draftId 草稿ID
     * @param graph   图参数
     * @return 处理结果
     */
    public FlowDraftGraphValidationResult validateDraftGraph(Long draftId, FlowDraftGraphUpdateDTO graph) {
        TenantFlowDefinition draft = tenantDefinitionRepository.getById(draftId);
        ArgumentAssert.notNull(draft, "租户Flow定义不存在");
        assertCompleteGraph(graph);
        assertStableFlowNodeKeys(graph.getExecutions());
        return validateCompleteGraph(draft.getFlowType(), graph.getExecutions(),
                graph.getGroups(),
                graph.getDisplayName(), graph.getDescription());
    }

    /**
     * 预览租户图节点删除/替换影响；不保存且不自动重连。
     *
     * @param draftId 草稿ID
     * @param graph   图参数
     * @return 处理结果
     */
    public FlowDraftMutationPreview previewDraftGraphMutation(Long draftId, FlowDraftGraphUpdateDTO graph) {
        TenantFlowDefinition draft = tenantDefinitionRepository.getById(draftId);
        ArgumentAssert.notNull(draft, "租户Flow定义不存在");
        assertCompleteGraph(graph);
        assertStableFlowNodeKeys(graph.getExecutions());
        List<Map<String, Object>> existingExecutions = getTenantExecutions(draftId);
        List<Map<String, Object>> existingEdges = getTenantEdges(draftId);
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
        TenantFlowDefinition def = tenantDefinitionRepository.getById(draftId);
        ArgumentAssert.notNull(def, "租户Flow定义不存在");
        ArgumentAssert.isTrue("DRAFT".equals(def.getStatus()), "只有草稿可以修改 Execution");
        checkLockVersion(def, lockVersion);
        assertSystemRequiredTasks(def.getFlowType(), executions);
        FlowTopologyCompilationService.CompileResult requested =
                topologyCompilationService.compile(def.getFlowType(), executions);
        ArgumentAssert.isTrue(requested.valid(),
                "拓扑编译失败: " + String.join("; ", requested.diagnostics()));
        List<Map<String, Object>> orderedExecutions = orderByCompiledDependencies(executions,
                requested.orderedFlowNodeKeys());

        // 边依赖 Execution：先清理边，再替换步骤，整个操作由事务保证原子性。
        tenantEdgeRepository.remove(new LambdaQueryWrapper<TenantFlowEdge>()
                .eq(TenantFlowEdge::getFlowDefinitionId, draftId));
        tenantExecutionRepository.remove(new LambdaQueryWrapper<TenantFlowExecution>()
                .eq(TenantFlowExecution::getFlowDefinitionId, draftId));

        // 写入已由固定依赖编译的 Execution。
        for (Map<String, Object> exec : orderedExecutions) {
            TenantFlowExecution entity = toTenantExecutionEntity(exec, def.getTenantId(), draftId);
            tenantExecutionRepository.save(entity);
        }
        List<Map<String, Object>> persistedExecutions = getTenantExecutions(draftId);
        // 结果边由服务端根据开发者声明的路由策略编译，不接受外部 edge 写入。
        // 提交集与持久化读回集在编译输入字段上等价，复用同一次编译产物，避免单次保存重复编译。
        List<Map<String, Object>> compiledEdges = requested.edges();
        FlowPublishValidator.ValidationResult validation = publishValidator.validate(
                def.getFlowType(), persistedExecutions, compiledEdges);
        ArgumentAssert.isTrue(validation.isValid(),
                "校验失败: " + String.join("; ", validation.getErrors()));
        saveTenantEdges(def.getTenantId(), draftId, compiledEdges);

        // 更新 content_hash 和 lock_version
        String hash = hashCalculator.calculate(def.getFlowType(), displayName,
                description, persistedExecutions, getTenantEdges(draftId), tenantGroupMaps(draftId));
        LambdaUpdateWrapper<TenantFlowDefinition> update = new LambdaUpdateWrapper<TenantFlowDefinition>()
                .eq(TenantFlowDefinition::getId, draftId)
                .eq(TenantFlowDefinition::getLockVersion, lockVersion)
                .set(TenantFlowDefinition::getContentHash, hash)
                .set(TenantFlowDefinition::getLockVersion, lockVersion + 1);
        update.set(TenantFlowDefinition::getDisplayName, displayName)
                .set(TenantFlowDefinition::getDescription, description);
        ArgumentAssert.isTrue(tenantDefinitionRepository.update(update), "乐观锁冲突，请重新获取草稿");

        return true;
    }

    /**
     * 校验租户草稿。
     *
     * @param draftId 草稿ID
     * @return 处理结果
     */
    public FlowPublishValidator.ValidationResult validateDraft(Long draftId) {
        TenantFlowDefinition draft = tenantDefinitionRepository.getById(draftId);
        ArgumentAssert.notNull(draft, "租户Flow定义不存在");
        List<Map<String, Object>> executions = getTenantExecutions(draftId);
        return publishValidator.validate(draft.getFlowType(), executions, getTenantEdges(draftId));
    }

    /**
     * 删除未发布租户草稿及其结果边、执行步骤。
     *
     * @param draftId 草稿ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDraft(Long draftId) {
        TenantFlowDefinition draft = tenantDefinitionRepository.getById(draftId);
        ArgumentAssert.notNull(draft, "租户Flow定义不存在");
        ArgumentAssert.isTrue("DRAFT".equals(draft.getStatus()), "只有草稿可以删除");
        tenantEdgeRepository.remove(new LambdaQueryWrapper<TenantFlowEdge>()
                .eq(TenantFlowEdge::getFlowDefinitionId, draftId));
        tenantExecutionRepository.remove(new LambdaQueryWrapper<TenantFlowExecution>()
                .eq(TenantFlowExecution::getFlowDefinitionId, draftId));
        return tenantDefinitionRepository.removeById(draftId);
    }

    /**
     * 发布租户草稿：原子切换为 CUSTOM。
     *
     * <p>事务内完成：
     * <ol>
     *   <li>重新校验</li>
     *   <li>旧 PUBLISHED -> RETIRED</li>
     *   <li>草稿 -> PUBLISHED</li>
     *   <li>选择状态切换为 CUSTOM</li>
     * </ol></p>
     *
     * @param draftId     草稿ID
     * @param lockVersion lock版本参数
     * @return 键值对结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publishDraft(Long draftId, Integer lockVersion) {
        return FlowPublishCommands.publish(tenantPublishScope(),
                new FlowValidationPipeline(topologyCompilationService, publishValidator),
                hashCalculator, draftId, lockVersion);
    }

    private FlowPublishCommands.Scope<TenantFlowDefinition> tenantPublishScope() {
        return new FlowPublishCommands.Scope<TenantFlowDefinition>() {
            @Override
            public TenantFlowDefinition requireDraft(Long draftId, Integer lockVersion) {
                TenantFlowDefinition draft = tenantDefinitionRepository.getById(draftId);
                ArgumentAssert.notNull(draft, "租户Flow定义不存在");
                ArgumentAssert.isTrue("DRAFT".equals(draft.getStatus()), "只有草稿可以发布");
                checkLockVersion(draft, lockVersion);
                return draft;
            }

            @Override
            public String flowType(TenantFlowDefinition draft) {
                return draft.getFlowType();
            }

            @Override
            public String displayName(TenantFlowDefinition draft) {
                return draft.getDisplayName();
            }

            @Override
            public String description(TenantFlowDefinition draft) {
                return draft.getDescription();
            }

            @Override
            public List<Map<String, Object>> loadExecutions(Long draftId, String flowType) {
                return getTenantExecutions(draftId);
            }

            @Override
            public List<Map<String, Object>> loadEdges(Long draftId) {
                return getTenantEdges(draftId);
            }

            @Override
            public List<Map<String, Object>> groupMaps(Long draftId) {
                return tenantGroupMaps(draftId);
            }

            @Override
            public Integer retireOld(TenantFlowDefinition draft) {
                TenantFlowDefinition oldPublished = getCurrentTenantPublished(draft.getTenantId(), draft.getFlowType());
                if (oldPublished == null || oldPublished.getId().equals(draft.getId())) {
                    return null;
                }
                tenantDefinitionRepository.update(new LambdaUpdateWrapper<TenantFlowDefinition>()
                        .eq(TenantFlowDefinition::getId, oldPublished.getId())
                        .set(TenantFlowDefinition::getStatus, "RETIRED")
                        .set(TenantFlowDefinition::getCurrentPublished, null));
                return oldPublished.getVersion();
            }

            @Override
            public void publishNew(TenantFlowDefinition draft, Integer lockVersion, String contentHash, LocalDateTime now) {
                tenantDefinitionRepository.update(new LambdaUpdateWrapper<TenantFlowDefinition>()
                        .eq(TenantFlowDefinition::getId, draft.getId())
                        .eq(TenantFlowDefinition::getLockVersion, lockVersion)
                        .set(TenantFlowDefinition::getStatus, "PUBLISHED")
                        .set(TenantFlowDefinition::getEnabled, true)
                        .set(TenantFlowDefinition::getCurrentPublished, true)
                        .set(TenantFlowDefinition::getContentHash, contentHash)
                        .set(TenantFlowDefinition::getPublishedAt, now)
                        .set(TenantFlowDefinition::getLockVersion, lockVersion + 1));
                updateSelection(loadSelection(draft.getTenantId(), draft.getFlowType()), draft.getTenantId(),
                        draft.getFlowType(), "CUSTOM", draft.getFlowKey());
                draft.setStatus("PUBLISHED");
                draft.setContentHash(contentHash);
                draft.setPublishedAt(now);
            }

            @Override
            public void afterPublish(TenantFlowDefinition draft, String contentHash, Integer oldVersion, LocalDateTime now) {
                eventOutboxPublisher.publish(FlowEventType.TENANT_FLOW_PUBLISHED,
                        draft.getTenantId(),
                        draft.getTenantId() + ":" + draft.getFlowType(),
                        FlowEventOutboxPublisher.payload(
                                "tenantId", draft.getTenantId(),
                                "flowKey", draft.getFlowKey(),
                                "flowType", draft.getFlowType(),
                                "version", draft.getVersion(),
                                "contentHash", contentHash));
                eventOutboxPublisher.publish(FlowEventType.TENANT_FLOW_SELECTION_CHANGED,
                        draft.getTenantId(),
                        draft.getTenantId() + ":" + draft.getFlowType(),
                        FlowEventOutboxPublisher.payload(
                                "tenantId", draft.getTenantId(),
                                "flowType", draft.getFlowType(),
                                "selectionMode", "CUSTOM",
                                "customFlowKey", draft.getFlowKey()));
                flowPublicationSecurityAuditPublisher.publish(FlowSecurityAuditContext.published(
                        draft.getFlowKey(), draft.getFlowType(), draft.getVersion(), contentHash,
                        oldVersion, draft.getTenantId(),
                        currentSubjectProvider.currentSubjectId(), AuthorizationServerCorrelation.current()));
                metricsRecorder.recordPublish("tenant", draft.getFlowType(), "SUCCESS");
            }

            @Override
            public Map<String, Object> versionInfo(TenantFlowDefinition draft, String contentHash, LocalDateTime now) {
                return toTenantVersionInfo(draft);
            }
        };
    }

    /**
     * 恢复默认：切换选择为 INHERIT_DEFAULT，保留历史版本。
     *
     * @param tenantId 租户ID
     * @param flowType 流程类型参数
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreDefault(String tenantId, String flowType) {
        TenantFlowSelection selection = loadSelection(tenantId, flowType);
        if (!selectionNeedsChange(selection, "INHERIT_DEFAULT", null)) {
            return true;
        }
        String previousCustomFlowKey = selection.getCustomFlowKey();
        TenantFlowDefinition previousPublished = getCurrentTenantPublished(selection.getTenantId(),
                selection.getFlowType());
        if (!updateSelection(selection, selection.getTenantId(), selection.getFlowType(),
                "INHERIT_DEFAULT", null)) {
            return false;
        }

        eventOutboxPublisher.publish(FlowEventType.TENANT_FLOW_SELECTION_CHANGED,
                selection.getTenantId(),
                selection.getTenantId() + ":" + selection.getFlowType(),
                FlowEventOutboxPublisher.payload(
                        "tenantId", selection.getTenantId(),
                        "flowType", selection.getFlowType(),
                        "selectionMode", "INHERIT_DEFAULT",
                        "customFlowKey", ""));
        flowPublicationSecurityAuditPublisher.restoreDefault(FlowSecurityAuditContext.defaultRestored(
                previousPublished == null ? previousCustomFlowKey : previousPublished.getFlowKey(),
                selection.getFlowType(), previousPublished == null ? null : previousPublished.getVersion(),
                previousPublished == null ? null : previousPublished.getContentHash(), selection.getTenantId(),
                currentSubjectProvider.currentSubjectId(), AuthorizationServerCorrelation.current()));

        return true;
    }

    /**
     * 与当前平台默认比较差异。
     *
     * @param tenantId 租户ID
     * @param flowType 流程类型参数
     * @return 差异信息（租户当前版本 vs 平台当前发布版本）
     */
    public Map<String, Object> diffWithDefault(String tenantId, String flowType) {
        Map<String, Object> result = new LinkedHashMap<>();

        // 租户当前版本
        TenantFlowDefinition tenantDef = getCurrentTenantPublished(tenantId, flowType);
        result.put("tenantVersion", tenantDef != null ? toTenantVersionInfo(tenantDef) : null);
        result.put("tenantExecutions", tenantDef != null ? getTenantExecutions(tenantDef.getId()) : new ArrayList<>());

        // 平台当前发布版本
        PlatformFlowDefinition platformDef = platformDefinitionRepository.getOne(
                new LambdaQueryWrapper<PlatformFlowDefinition>()
                        .eq(PlatformFlowDefinition::getFlowType, flowType)
                        .eq(PlatformFlowDefinition::getStatus, "PUBLISHED")
                        .eq(PlatformFlowDefinition::getCurrentPublished, true)
                        .eq(PlatformFlowDefinition::getEnabled, true));
        result.put("platformVersion", platformDef != null ? toPlatformVersionInfo(platformDef) : null);
        result.put("platformExecutions", platformDef != null ? getPlatformExecutions(platformDef.getId()) : new ArrayList<>());

        // hash 比较
        if (tenantDef != null && platformDef != null) {
            result.put("contentMatch",
                    equalsStr(tenantDef.getContentHash(), platformDef.getContentHash()));
        } else {
            result.put("contentMatch", false);
        }

        return result;
    }

    /**
     * 获取租户当前已发布版本。
     *
     * @param tenantId 租户ID
     * @param flowType 流程类型参数
     * @return 处理结果
     */
    public TenantFlowDefinition getCurrentTenantPublished(String tenantId, String flowType) {
        return tenantDefinitionRepository.getOne(new LambdaQueryWrapper<TenantFlowDefinition>()
                .eq(TenantFlowDefinition::getTenantId, tenantId)
                .eq(TenantFlowDefinition::getFlowType, flowType)
                .eq(TenantFlowDefinition::getStatus, "PUBLISHED")
                .eq(TenantFlowDefinition::getCurrentPublished, true));
    }

    /**
     * 获取租户版本历史。
     *
     * @param tenantId 租户ID
     * @param flowKey  流程键参数
     * @return 结果列表，无匹配记录时为空
     */
    public List<Map<String, Object>> getVersionHistory(String tenantId, String flowKey) {
        List<TenantFlowDefinition> versions = tenantDefinitionRepository.list(
                new LambdaQueryWrapper<TenantFlowDefinition>()
                        .eq(TenantFlowDefinition::getTenantId, tenantId)
                        .eq(TenantFlowDefinition::getFlowKey, flowKey)
                        .orderByDesc(TenantFlowDefinition::getVersion));
        return versions.stream().map(this::toTenantVersionInfo).collect(Collectors.toList());
    }

    // ==================== 私有辅助方法 ====================

    private TenantFlowSelection loadSelection(String tenantId, String flowType) {
        return selectionRepository.getOne(
                new LambdaQueryWrapper<TenantFlowSelection>()
                        .eq(TenantFlowSelection::getTenantId, tenantId)
                        .eq(TenantFlowSelection::getFlowType, flowType));
    }

    private boolean updateSelection(TenantFlowSelection sel, String tenantId, String flowType,
                                    String mode, String customFlowKey) {
        if (!selectionNeedsChange(sel, mode, customFlowKey)) {
            return true;
        }
        if (sel == null) {
            TenantFlowSelection created = new TenantFlowSelection()
                    .setTenantId(tenantId)
                    .setFlowType(flowType)
                    .setLockVersion(0);
            created.setSelectionMode(mode)
                    .setCustomFlowKey(customFlowKey)
                    .setChangedAt(LocalDateTime.now());
            return selectionRepository.save(created);
        }
        // 显式 UPDATE（含把 custom_flow_key 置 null）：实体更新默认忽略 null 字段，
        // 恢复默认时残留的 custom_flow_key 会让 selections 接口与「生效 Key」列继续显示旧自定义流程。
        // 用字符串列名 UpdateWrapper：lambda 缓存在纯单测环境不可用，列清单与 tenant_flow_selection 表结构一致。
        boolean updated = selectionRepository.update(new UpdateWrapper<TenantFlowSelection>()
                .eq("tenant_id", tenantId)
                .eq("flow_type", flowType)
                .set("selection_mode", mode)
                .set("custom_flow_key", customFlowKey)
                .set("changed_at", LocalDateTime.now()));
        sel.setSelectionMode(mode)
                .setCustomFlowKey(customFlowKey)
                .setChangedAt(LocalDateTime.now());
        return updated;
    }

    private boolean selectionNeedsChange(TenantFlowSelection selection, String mode, String customFlowKey) {
        if (selection == null) {
            return !"INHERIT_DEFAULT".equals(mode) || !isBlank(customFlowKey);
        }
        return !equalsStr(selection.getSelectionMode(), mode)
                || !equalsStr(selection.getCustomFlowKey(), customFlowKey);
    }

    private int getNextTenantVersion(String tenantId, String flowKey) {
        List<TenantFlowDefinition> existing = tenantDefinitionRepository.list(
                new LambdaQueryWrapper<TenantFlowDefinition>()
                        .eq(TenantFlowDefinition::getTenantId, tenantId)
                        .eq(TenantFlowDefinition::getFlowKey, flowKey));
        return existing.stream()
                .mapToInt(TenantFlowDefinition::getVersion)
                .max()
                .orElse(0) + 1;
    }

    private String deriveTenantFlowKey(String tenantId, String flowType) {
        return flowType + "-custom";
    }

    private void copyPlatformExecutionsAndEdges(Long platformDefId, TenantFlowDefinition tenantDefinition) {
        Long tenantDefId = tenantDefinition.getId();
        List<PlatformFlowExecution> source = platformExecutionRepository.list(
                new LambdaQueryWrapper<PlatformFlowExecution>()
                        .eq(PlatformFlowExecution::getFlowDefinitionId, platformDefId)
                        .orderByAsc(PlatformFlowExecution::getId));
        Map<Long, Long> executionIdMap = new LinkedHashMap<>();
        for (PlatformFlowExecution exec : source) {
            TenantFlowExecution copy = new TenantFlowExecution()
                    .setFlowDefinitionId(tenantDefId)
                    .setTenantId(tenantDefinition.getTenantId())
                    .setFlowNodeKey(exec.getFlowNodeKey())
                    .setTaskId(exec.getTaskId())
                    .setRequirement(exec.getRequirement())
                    .setConditionEvaluatorId(exec.getConditionEvaluatorId())
                    .setConfig(exec.getConfig());
            tenantExecutionRepository.save(copy);
            executionIdMap.put(exec.getId(), copy.getId());
        }
        List<PlatformFlowEdge> sourceEdges = platformEdgeRepository.list(
                new LambdaQueryWrapper<PlatformFlowEdge>()
                        .eq(PlatformFlowEdge::getFlowDefinitionId, platformDefId)
                        .orderByAsc(PlatformFlowEdge::getSortNo));
        for (PlatformFlowEdge edge : sourceEdges) {
            tenantEdgeRepository.save(new TenantFlowEdge().setFlowDefinitionId(tenantDefId)
                    .setTenantId(tenantDefinition.getTenantId())
                    .setSourceFlowNodeKey(edge.getSourceFlowNodeKey())
                    .setTargetFlowNodeKey(edge.getTargetFlowNodeKey())
                    .setRouteDirective(edge.getRouteDirective())
                    .setSystemManaged(edge.getSystemManaged())
                    .setOutcome(edge.getOutcome())
                    .setLabel(edge.getLabel()).setSortNo(edge.getSortNo()));
        }
    }

    private List<Map<String, Object>> getTenantEdges(Long definitionId) {
        List<TenantFlowEdge> edges = tenantEdgeRepository.list(new LambdaQueryWrapper<TenantFlowEdge>()
                .eq(TenantFlowEdge::getFlowDefinitionId, definitionId)
                .orderByAsc(TenantFlowEdge::getSortNo));
        List<Map<String, Object>> result = new ArrayList<>(edges.size());
        for (TenantFlowEdge edge : edges) {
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

    private void saveTenantEdges(String tenantId, Long definitionId, List<Map<String, Object>> edges) {
        if (edges == null) {
            return;
        }
        int sortNo = 10;
        for (Map<String, Object> edge : edges) {
            TenantFlowEdge entity = new TenantFlowEdge().setFlowDefinitionId(definitionId)
                    .setTenantId(tenantId)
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
            tenantEdgeRepository.save(entity);
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> getTenantExecutions(Long defId) {
        List<TenantFlowExecution> execs = tenantExecutionRepository.list(
                new LambdaQueryWrapper<TenantFlowExecution>()
                        .eq(TenantFlowExecution::getFlowDefinitionId, defId)
                        .orderByAsc(TenantFlowExecution::getId));
        return toExecutionMaps(execs);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> getPlatformExecutions(Long defId) {
        List<PlatformFlowExecution> execs = platformExecutionRepository.list(
                new LambdaQueryWrapper<PlatformFlowExecution>()
                        .eq(PlatformFlowExecution::getFlowDefinitionId, defId)
                        .orderByAsc(PlatformFlowExecution::getId));
        List<Map<String, Object>> result = new ArrayList<>(execs.size());
        for (PlatformFlowExecution e : execs) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("flowNodeKey", e.getFlowNodeKey());
            m.put("taskId", e.getTaskId());
            m.put("requirement", e.getRequirement());
            m.put("conditionEvaluatorId", e.getConditionEvaluatorId());
            m.put("config", parseConfig(e.getConfig()));
            result.add(m);
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> toExecutionMaps(List<TenantFlowExecution> execs) {
        List<Map<String, Object>> result = new ArrayList<>(execs.size());
        for (TenantFlowExecution e : execs) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId());
            m.put("flowNodeKey", e.getFlowNodeKey());
            m.put("taskId", e.getTaskId());
            m.put("requirement", e.getRequirement());
            m.put("conditionEvaluatorId", e.getConditionEvaluatorId());
            m.put("config", parseConfig(e.getConfig()));
            result.add(m);
        }
        return result;
    }

    private TenantFlowExecution toTenantExecutionEntity(Map<String, Object> exec, String tenantId, Long defId) {
        TenantFlowExecution entity = new TenantFlowExecution()
                .setFlowDefinitionId(defId)
                .setTenantId(tenantId)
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

    private void assertSystemRequiredTasks(String flowType, List<Map<String, Object>> executions) {
        List<String> errors = publishValidator.validateSystemRequiredTasks(flowType, executions);
        ArgumentAssert.isTrue(errors.isEmpty(), "校验失败: " + String.join("; ", errors));
    }

    /**
     * 按框架组规则校验租户草稿/发布单元的组定义。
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

    private void checkLockVersion(TenantFlowDefinition def, Integer lockVersion) {
        if (lockVersion != null) {
            ArgumentAssert.isTrue(lockVersion.equals(def.getLockVersion()),
                    "乐观锁冲突，请重新获取草稿");
        }
    }

    private Map<String, Object> toTenantVersionInfo(TenantFlowDefinition def) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", def.getId());
        m.put("tenantId", def.getTenantId());
        m.put("flowKey", def.getFlowKey());
        m.put("flowType", def.getFlowType());
        m.put("version", def.getVersion());
        m.put("status", def.getStatus());
        m.put("enabled", def.getEnabled());
        m.put("displayName", def.getDisplayName());
        m.put("description", def.getDescription());
        m.put("contentHash", def.getContentHash());
        m.put("derivedFromDefaultKey", def.getDerivedFromDefaultKey());
        m.put("derivedFromDefaultVersion", def.getDerivedFromDefaultVersion());
        m.put("lockVersion", def.getLockVersion());
        m.put("publishedAt", def.getPublishedAt());
        return m;
    }

    private Map<String, Object> toPlatformVersionInfo(PlatformFlowDefinition def) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", def.getId());
        m.put("flowKey", def.getFlowKey());
        m.put("flowType", def.getFlowType());
        m.put("version", def.getVersion());
        m.put("status", def.getStatus());
        m.put("contentHash", def.getContentHash());
        return m;
    }

    private static Object parseConfig(String config) {
        if (config == null || config.isEmpty()) {
            return null;
        }
        return JsonUtils.getJson().toJavaObject(config, Object.class);
    }

    /**
     * 解析任务的完整能力摘要，供替换影响预检比较旧/新 outcome、交互和评估器差异。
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

    private static boolean equalsStr(String a, String b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.equals(b);
    }
}
