package com.github.sparkzxl.oauth.administration.platform.infrastructure.catalog;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.iam.flow.ExecutionRequirement;
import com.github.sparkzxl.iam.flow.FlowDefinition;
import com.github.sparkzxl.iam.flow.FlowExecution;
import com.github.sparkzxl.iam.flow.FlowSource;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.binding.FlowResolutionResult;
import com.github.sparkzxl.iam.flow.binding.VersionedFlowLoader;
import com.github.sparkzxl.iam.flow.graph.FlowEdge;
import com.github.sparkzxl.iam.flow.graph.FlowGraphIdentifier;
import com.github.sparkzxl.iam.flow.graph.FlowOutcome;
import com.github.sparkzxl.iam.flow.graph.FlowRouteDirective;
import com.github.sparkzxl.iam.flow.source.FlowDefinitionLoader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowContentHashCalculator;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowGroupRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowEdge;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowGroup;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowEdge;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowExecution;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowGroup;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * 数据库版本化 Flow Catalog。
 *
 * <p>实现 {@link VersionedFlowLoader}（V2 精确版本加载）和 {@link FlowDefinitionLoader}
 * （引擎兼容），从 V2 平台默认和租户自定义表读取 Flow 定义。</p>
 *
 * <p>关键不变量：
 * <ul>
 *   <li>数据库异常不被转换为 NOT_FOUND，而是返回 UNAVAILABLE</li>
 *   <li>已发布版本不可变，按精确版本读取（含 RETIRED 供 Resume 使用）</li>
 *   <li>只有真实 NOT_FOUND 才允许降级到代码内置基线</li>
 * </ul></p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DatabaseVersionedFlowCatalog implements VersionedFlowLoader, FlowDefinitionLoader {

    private final PlatformFlowDefinitionRepository platformDefRepo;
    private final PlatformFlowExecutionRepository platformExecRepo;
    private final PlatformFlowEdgeRepository platformEdgeRepo;
    private final PlatformFlowGroupRepository platformGroupRepo;
    private final TenantFlowDefinitionRepository tenantDefRepo;
    private final TenantFlowExecutionRepository tenantExecRepo;
    private final TenantFlowEdgeRepository tenantEdgeRepo;
    private final TenantFlowGroupRepository tenantGroupRepo;
    private final FlowContentHashCalculator hashCalculator;
    /**
     * Flow 图行缓存。
     *
     * <p>框架在一次授权交互里会解析两次 Flow（授权路由判定 + Flow 执行/恢复），此前每次解析都按
     * {@code flow_definition_id} 读 execution/edge/group 三张表；这里按
     * {@code (source, definitionId, lockVersion)} 缓存，键随图内容变化（草稿保存/节点命令/发布都会
     * 让 lockVersion +1），因此不会下发旧图。</p>
     */
    private final CacheService cacheService;

    // ==================== 版本化流程加载器 ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult loadPlatformDefault(FlowType flowType) {
        try {
            List<PlatformFlowDefinition> candidates = platformDefRepo.list(
                    new LambdaQueryWrapper<PlatformFlowDefinition>()
                            .eq(PlatformFlowDefinition::getFlowType, flowType.value())
                            .eq(PlatformFlowDefinition::getStatus, "PUBLISHED"));
            if (candidates.isEmpty()) {
                return FlowResolutionResult.notFound(FlowSource.PLATFORM_DEFAULT, flowType);
            }
            if (candidates.size() > 1) {
                return ambiguousPlatform(candidates, flowType.value());
            }
            PlatformFlowDefinition def = candidates.get(0);
            if (!Boolean.TRUE.equals(def.getEnabled())) {
                return FlowResolutionResult.disabled(FlowSource.PLATFORM_DEFAULT,
                        def.getFlowKey(), def.getVersion());
            }
            return toResolved(FlowSource.PLATFORM_DEFAULT, def,
                    loadPlatformExecutions(def.getId(), def.getLockVersion()),
                    loadPlatformEdges(def.getId(), def.getLockVersion()));
        } catch (DataAccessException e) {
            log.error("Platform default load failed for flowType={}: {}", flowType, e.getMessage());
            return FlowResolutionResult.unavailable(FlowSource.PLATFORM_DEFAULT,
                    flowType.value(), e.getMessage());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult loadPlatformDefaultByKey(String flowKey) {
        try {
            List<PlatformFlowDefinition> candidates = platformDefRepo.list(
                    new LambdaQueryWrapper<PlatformFlowDefinition>()
                            .eq(PlatformFlowDefinition::getFlowKey, flowKey)
                            .eq(PlatformFlowDefinition::getStatus, "PUBLISHED"));
            if (candidates.isEmpty()) {
                return FlowResolutionResult.notFound(FlowSource.PLATFORM_DEFAULT, null);
            }
            if (candidates.size() > 1) {
                return ambiguousPlatform(candidates, flowKey);
            }
            PlatformFlowDefinition def = candidates.get(0);
            if (!Boolean.TRUE.equals(def.getEnabled())) {
                return FlowResolutionResult.disabled(FlowSource.PLATFORM_DEFAULT,
                        flowKey, def.getVersion());
            }
            return toResolved(FlowSource.PLATFORM_DEFAULT, def,
                    loadPlatformExecutions(def.getId(), def.getLockVersion()),
                    loadPlatformEdges(def.getId(), def.getLockVersion()));
        } catch (DataAccessException e) {
            log.error("Platform default load failed for flowKey={}: {}", flowKey, e.getMessage());
            return FlowResolutionResult.unavailable(FlowSource.PLATFORM_DEFAULT,
                    flowKey, e.getMessage());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult loadTenantCustom(String tenantId, String flowKey) {
        try {
            List<TenantFlowDefinition> candidates = tenantDefRepo.list(
                    new LambdaQueryWrapper<TenantFlowDefinition>()
                            .eq(TenantFlowDefinition::getTenantId, tenantId)
                            .eq(TenantFlowDefinition::getFlowKey, flowKey)
                            .eq(TenantFlowDefinition::getStatus, "PUBLISHED"));
            if (candidates.isEmpty()) {
                return FlowResolutionResult.notFound(FlowSource.TENANT_CUSTOM, null);
            }
            if (candidates.size() > 1) {
                return FlowResolutionResult.ambiguous(FlowSource.TENANT_CUSTOM, flowKey,
                        candidates.stream().map(TenantFlowDefinition::getFlowKey)
                                .collect(Collectors.toList()));
            }
            TenantFlowDefinition def = candidates.get(0);
            if (!Boolean.TRUE.equals(def.getEnabled())) {
                return FlowResolutionResult.disabled(FlowSource.TENANT_CUSTOM,
                        flowKey, def.getVersion());
            }
            return toTenantResolved(def, loadTenantExecutions(def.getId(), def.getLockVersion()),
                    loadTenantEdges(def.getId(), def.getLockVersion()));
        } catch (DataAccessException e) {
            log.error("Tenant custom load failed for tenant={}, flowKey={}: {}",
                    tenantId, flowKey, e.getMessage());
            return FlowResolutionResult.unavailable(FlowSource.TENANT_CUSTOM,
                    flowKey, e.getMessage());
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowResolutionResult loadByVersion(FlowSource source, String flowKey, int version) {
        try {
            if (source == FlowSource.PLATFORM_DEFAULT) {
                PlatformFlowDefinition def = platformDefRepo.getOne(
                        new LambdaQueryWrapper<PlatformFlowDefinition>()
                                .eq(PlatformFlowDefinition::getFlowKey, flowKey)
                                .eq(PlatformFlowDefinition::getVersion, version)
                                .in(PlatformFlowDefinition::getStatus, "PUBLISHED", "RETIRED"));
                if (def == null) {
                    return FlowResolutionResult.notFound(source, null);
                }
                return toResolved(source, def, loadPlatformExecutions(def.getId(), def.getLockVersion()),
                        loadPlatformEdges(def.getId(), def.getLockVersion()));
            } else if (source == FlowSource.TENANT_CUSTOM) {
                // 租户查询需要租户上下文——使用 MyBatis-Plus 拦截器
                TenantFlowDefinition def = tenantDefRepo.getOne(
                        new LambdaQueryWrapper<TenantFlowDefinition>()
                                .eq(TenantFlowDefinition::getFlowKey, flowKey)
                                .eq(TenantFlowDefinition::getVersion, version)
                                .in(TenantFlowDefinition::getStatus, "PUBLISHED", "RETIRED"));
                if (def == null) {
                    return FlowResolutionResult.notFound(source, null);
                }
                return toTenantResolved(def, loadTenantExecutions(def.getId(), def.getLockVersion()),
                        loadTenantEdges(def.getId(), def.getLockVersion()));
            }
            return FlowResolutionResult.notFound(source, null);
        } catch (DataAccessException e) {
            log.error("Version load failed for source={}, flowKey={}, version={}: {}",
                    source, flowKey, version, e.getMessage());
            return FlowResolutionResult.unavailable(source, flowKey, e.getMessage());
        }
    }

    // ==================== FlowDefinitionLoader（引擎兼容） ====================

    /**
     * 引擎兼容：返回平台默认当前已发布版本。
     *
     * <p>V2 模型下选择逻辑由 {@code V2FlowSelectionResolver} 处理，
     * 此方法仅返回平台默认供 DefaultFlowResolver 使用。</p>
     *
     * @param flowType 流程类型参数
     * @return 结果列表，无匹配记录时为空
     */
    @Override
    public List<FlowDefinition> loadFlows(FlowType flowType) {
        FlowResolutionResult result = loadPlatformDefault(flowType);
        if (result.isResolved()) {
            return Collections.singletonList(
                    ((FlowResolutionResult.Resolved) result).definition());
        }
        return Collections.emptyList();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FlowDefinition loadFlowByKey(String flowKey) {
        FlowResolutionResult result = loadPlatformDefaultByKey(flowKey);
        if (result.isResolved()) {
            return ((FlowResolutionResult.Resolved) result).definition();
        }
        return null;
    }

    // ==================== 转换辅助方法 ====================

    private FlowResolutionResult toResolved(FlowSource source, PlatformFlowDefinition def,
                                            List<PlatformFlowExecution> execs, List<PlatformFlowEdge> edges) {
        FlowResolutionResult.Invalid invalid = invalidWhenGraphIsMissing(source, def.getFlowKey(),
                def.getVersion(), execs, edges);
        if (invalid != null) {
            return invalid;
        }
        FlowDefinition flowDef = toFlowDefinition(def.getFlowKey(), def.getFlowType(),
                def.getDescription(), def.getDisplayName(),
                Boolean.TRUE.equals(def.getEnabled()), execs, edges, this::platformExecToFlowExecution,
                this::platformEdgesToFlowEdges,
                platformFlowGroups(def.getId(), def.getLockVersion()));
        String calculatedHash = calculatePlatformContentHash(def);
        if (!Objects.equals(def.getContentHash(), calculatedHash)) {
            log.error("Flow definition content hash mismatch: flowKey={}, version={}, stored={}, calculated={}"
                            + ", executions={}, edges={}, groups={}",
                    def.getFlowKey(), def.getVersion(), def.getContentHash(), calculatedHash,
                    execs == null ? 0 : execs.size(), edges == null ? 0 : edges.size(),
                    platformGroupMaps(def.getId(), def.getLockVersion()).size());
            return FlowResolutionResult.definitionHashMismatch(source, def.getFlowKey(), def.getVersion());
        }
        return FlowResolutionResult.resolved(source, def.getFlowKey(), def.getVersion(),
                calculatedHash, flowDef);
    }

    /**
     * 按运行期门禁使用的同一装配路径计算平台定义当前摘要。
     *
     * <p>一次性摘要重算入口必须复用本方法，避免出现"重算算法"与"门禁算法"两套实现而再次漂移。</p>
     *
     * @param def 平台 Flow 定义行
     * @return 16 进制 SHA-256，64 字符
     */
    public String calculatePlatformContentHash(PlatformFlowDefinition def) {
        return hashCalculator.calculate(def.getFlowType(), def.getDisplayName(),
                def.getDescription(),
                platformExecutionMaps(loadPlatformExecutions(def.getId(), def.getLockVersion())),
                platformEdgeMaps(loadPlatformEdges(def.getId(), def.getLockVersion())),
                platformGroupMaps(def.getId(), def.getLockVersion()));
    }

    /**
     * 按运行期门禁使用的同一装配路径计算租户自定义定义当前摘要。
     *
     * @param def 租户 Flow 定义行
     * @return 16 进制 SHA-256，64 字符
     */
    public String calculateTenantContentHash(TenantFlowDefinition def) {
        return hashCalculator.calculate(def.getFlowType(), def.getDisplayName(),
                def.getDescription(),
                tenantExecutionMaps(loadTenantExecutions(def.getId(), def.getLockVersion())),
                tenantEdgeMaps(loadTenantEdges(def.getId(), def.getLockVersion())),
                tenantGroupMaps(def.getId(), def.getLockVersion()));
    }

    private FlowResolutionResult toTenantResolved(TenantFlowDefinition def,
                                                  List<TenantFlowExecution> execs, List<TenantFlowEdge> edges) {
        FlowResolutionResult.Invalid invalid = invalidWhenGraphIsMissing(FlowSource.TENANT_CUSTOM,
                def.getFlowKey(), def.getVersion(), execs, edges);
        if (invalid != null) {
            return invalid;
        }
        FlowDefinition flowDef = toFlowDefinition(def.getFlowKey(), def.getFlowType(),
                def.getDescription(), def.getDisplayName(),
                Boolean.TRUE.equals(def.getEnabled()), execs, edges, this::tenantExecToFlowExecution,
                this::tenantEdgesToFlowEdges,
                tenantFlowGroups(def.getId(), def.getLockVersion()));
        String calculatedHash = calculateTenantContentHash(def);
        if (!Objects.equals(def.getContentHash(), calculatedHash)) {
            return FlowResolutionResult.definitionHashMismatch(FlowSource.TENANT_CUSTOM,
                    def.getFlowKey(), def.getVersion());
        }
        return FlowResolutionResult.resolved(FlowSource.TENANT_CUSTOM, def.getFlowKey(),
                def.getVersion(), calculatedHash, flowDef);
    }

    private <E> FlowDefinition toFlowDefinition(String flowKey, String flowType,
                                                String description, String displayName,
                                                boolean enabled, List<E> execs, List<?> edges,
                                                ExecutionConverter<E> converter, EdgeConverter<E> edgeConverter) {
        return toFlowDefinition(flowKey, flowType, description, displayName, enabled, execs, edges,
                converter, edgeConverter, java.util.Collections.<com.github.sparkzxl.iam.flow.FlowGroup>emptyList());
    }

    /**
     * 组装 FlowDefinition，并把显式组定义一并交给引擎。
     *
     * <p>组级 requirement/条件与成员顺序由宿主组表提供；不传组时保持历史行为（无组图）。</p>
     */
    private <E> FlowDefinition toFlowDefinition(String flowKey, String flowType,
                                                String description, String displayName,
                                                boolean enabled, List<E> execs, List<?> edges,
                                                ExecutionConverter<E> converter, EdgeConverter<E> edgeConverter,
                                                List<com.github.sparkzxl.iam.flow.FlowGroup> groups) {
        List<FlowExecution> flowExecs = new ArrayList<>();
        if (execs != null) {
            for (E exec : execs) {
                flowExecs.add(converter.convert(exec));
            }
        }
        return new FlowDefinition(flowKey, FlowType.fromValue(flowType), description, displayName, enabled,
                flowExecs, edgeConverter.convert(execs, edges), groups);
    }

    /**
     * 读取平台组定义并转换为核心 FlowGroup。
     */
    private List<com.github.sparkzxl.iam.flow.FlowGroup> platformFlowGroups(Long flowDefinitionId,
                                                                            Integer lockVersion) {
        List<com.github.sparkzxl.iam.flow.FlowGroup> result =
                new ArrayList<com.github.sparkzxl.iam.flow.FlowGroup>();
        for (PlatformFlowGroup group : platformGroupRows(flowDefinitionId, lockVersion)) {
            result.add(toFlowGroup(group.getGroupKey(), group.getGroupType(), group.getRequirement(),
                    group.getMemberFlowNodeKeys(), group.getConditionEvaluatorId(), group.getParentGroupKey()));
        }
        return result;
    }

    /**
     * 读取租户组定义并转换为核心 FlowGroup。
     */
    private List<com.github.sparkzxl.iam.flow.FlowGroup> tenantFlowGroups(Long flowDefinitionId,
                                                                          Integer lockVersion) {
        List<com.github.sparkzxl.iam.flow.FlowGroup> result =
                new ArrayList<com.github.sparkzxl.iam.flow.FlowGroup>();
        for (TenantFlowGroup group : tenantGroupRows(flowDefinitionId, lockVersion)) {
            result.add(toFlowGroup(group.getGroupKey(), group.getGroupType(), group.getRequirement(),
                    group.getMemberFlowNodeKeys(), group.getConditionEvaluatorId(), group.getParentGroupKey()));
        }
        return result;
    }

    private List<PlatformFlowGroup> platformGroupRows(Long flowDefinitionId, Integer lockVersion) {
        return cacheService.get(AuthCacheKey.flowGraphRowsKey("platform-group", flowDefinitionId, lockVersion),
                key -> platformGroupRepo.list(new LambdaQueryWrapper<PlatformFlowGroup>()
                        .eq(PlatformFlowGroup::getFlowDefinitionId, flowDefinitionId)
                        .orderByAsc(PlatformFlowGroup::getSortNo)), false);
    }

    private List<TenantFlowGroup> tenantGroupRows(Long flowDefinitionId, Integer lockVersion) {
        return cacheService.get(AuthCacheKey.flowGraphRowsKey("tenant-group", flowDefinitionId, lockVersion),
                key -> tenantGroupRepo.list(new LambdaQueryWrapper<TenantFlowGroup>()
                        .eq(TenantFlowGroup::getFlowDefinitionId, flowDefinitionId)
                        .orderByAsc(TenantFlowGroup::getSortNo)), false);
    }

    private List<Map<String, Object>> platformGroupMaps(Long flowDefinitionId, Integer lockVersion) {
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (PlatformFlowGroup group : platformGroupRows(flowDefinitionId, lockVersion)) {
            result.add(groupMap(group.getGroupKey(), group.getGroupType(), group.getRequirement(),
                    group.getConditionEvaluatorId(), group.getParentGroupKey(), group.getMemberFlowNodeKeys()));
        }
        return result;
    }

    private List<Map<String, Object>> tenantGroupMaps(Long flowDefinitionId, Integer lockVersion) {
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (TenantFlowGroup group : tenantGroupRows(flowDefinitionId, lockVersion)) {
            result.add(groupMap(group.getGroupKey(), group.getGroupType(), group.getRequirement(),
                    group.getConditionEvaluatorId(), group.getParentGroupKey(), group.getMemberFlowNodeKeys()));
        }
        return result;
    }

    private static Map<String, Object> groupMap(String groupKey, String type, String requirement,
                                                String conditionEvaluatorId, String parentGroupKey,
                                                String memberFlowNodeKeys) {
        Map<String, Object> value = new LinkedHashMap<String, Object>();
        value.put("groupKey", groupKey);
        value.put("type", type);
        value.put("requirement", requirement);
        value.put("conditionEvaluatorId", conditionEvaluatorId);
        value.put("parentGroupKey", parentGroupKey);
        value.put("memberFlowNodeKeys", splitMemberKeys(memberFlowNodeKeys));
        return value;
    }

    private static List<String> splitMemberKeys(String memberFlowNodeKeys) {
        List<String> result = new ArrayList<String>();
        if (memberFlowNodeKeys == null) {
            return result;
        }
        for (String member : memberFlowNodeKeys.split(",")) {
            if (!member.trim().isEmpty()) {
                result.add(member.trim());
            }
        }
        return result;
    }

    private static com.github.sparkzxl.iam.flow.FlowGroup toFlowGroup(String groupKey, String type,
                                                                      String requirement, String memberFlowNodeKeys,
                                                                      String conditionEvaluatorId,
                                                                      String parentGroupKey) {
        return new com.github.sparkzxl.iam.flow.FlowGroup(groupKey,
                com.github.sparkzxl.iam.flow.FlowGroupType.valueOf(
                        type == null || type.trim().isEmpty() ? "SUBFLOW" : type.trim()),
                com.github.sparkzxl.iam.flow.ExecutionRequirement.valueOf(requirement),
                splitMemberKeys(memberFlowNodeKeys), conditionEvaluatorId, parentGroupKey);
    }

    private FlowResolutionResult.Ambiguous ambiguousPlatform(List<PlatformFlowDefinition> candidates,
                                                             String requestedKey) {
        return FlowResolutionResult.ambiguous(FlowSource.PLATFORM_DEFAULT, requestedKey,
                candidates.stream().map(PlatformFlowDefinition::getFlowKey).collect(Collectors.toList()));
    }

    private List<Map<String, Object>> platformExecutionMaps(List<PlatformFlowExecution> executions) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (PlatformFlowExecution execution : executions) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("taskId", execution.getTaskId());
            value.put("requirement", execution.getRequirement());
            value.put("conditionEvaluatorId", execution.getConditionEvaluatorId());
            value.put("config", parseConfig(execution.getConfig()));
            result.add(value);
        }
        return result;
    }

    private List<Map<String, Object>> platformEdgeMaps(List<PlatformFlowEdge> edges) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (PlatformFlowEdge edge : edges) {
            result.add(edgeMap(edge.getSourceFlowNodeKey(), edge.getTargetFlowNodeKey(),
                    edge.getRouteDirective(), edge.getOutcome(), edge.getLabel(), edge.getSortNo()));
        }
        return result;
    }

    private List<Map<String, Object>> tenantExecutionMaps(List<TenantFlowExecution> executions) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (TenantFlowExecution execution : executions) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("taskId", execution.getTaskId());
            value.put("requirement", execution.getRequirement());
            value.put("conditionEvaluatorId", execution.getConditionEvaluatorId());
            value.put("config", parseConfig(execution.getConfig()));
            result.add(value);
        }
        return result;
    }

    private List<Map<String, Object>> tenantEdgeMaps(List<TenantFlowEdge> edges) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (TenantFlowEdge edge : edges) {
            result.add(edgeMap(edge.getSourceFlowNodeKey(), edge.getTargetFlowNodeKey(),
                    edge.getRouteDirective(), edge.getOutcome(), edge.getLabel(), edge.getSortNo()));
        }
        return result;
    }

    private static Map<String, Object> edgeMap(String source, String target, String directive,
                                               String outcome, String label, Integer sortNo) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("sourceFlowNodeKey", source);
        value.put("targetFlowNodeKey", target);
        value.put("routeDirective", directive);
        value.put("outcome", outcome);
        value.put("label", label);
        value.put("sortNo", sortNo);
        return value;
    }

    private static FlowResolutionResult.Invalid invalidWhenGraphIsMissing(FlowSource source, String flowKey,
                                                                          int version, List<?> executions,
                                                                          List<?> edges) {
        if (executions != null && !executions.isEmpty() && (edges == null || edges.isEmpty())) {
            return FlowResolutionResult.invalid(source, flowKey, version,
                    Collections.singletonList("已发布 Flow 缺少显式结果边；请先执行图数据补全迁移"));
        }
        return null;
    }

    private FlowExecution platformExecToFlowExecution(PlatformFlowExecution exec) {
        return new FlowExecution(flowNodeKey(exec.getFlowNodeKey(), exec.getId()), exec.getTaskId(),
                ExecutionRequirement.valueOf(exec.getRequirement()), 0,
                exec.getConditionEvaluatorId(),
                parseConfig(exec.getConfig()));
    }

    private FlowExecution tenantExecToFlowExecution(TenantFlowExecution exec) {
        return new FlowExecution(flowNodeKey(exec.getFlowNodeKey(), exec.getId()), exec.getTaskId(),
                ExecutionRequirement.valueOf(exec.getRequirement()), 0,
                exec.getConditionEvaluatorId(),
                parseConfig(exec.getConfig()));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseConfig(String config) {
        if (config == null || config.isEmpty()) {
            return null;
        }
        Object parsed = JsonUtils.getJson().toJavaObject(config, Object.class);
        return parsed instanceof Map ? (Map<String, Object>) parsed : null;
    }

    private List<PlatformFlowExecution> loadPlatformExecutions(Long defId, Integer lockVersion) {
        return cacheService.get(AuthCacheKey.flowGraphRowsKey("platform-execution", defId, lockVersion),
                key -> platformExecRepo.list(new LambdaQueryWrapper<PlatformFlowExecution>()
                        .eq(PlatformFlowExecution::getFlowDefinitionId, defId)
                        .orderByAsc(PlatformFlowExecution::getId)), false);
    }

    private List<PlatformFlowEdge> loadPlatformEdges(Long defId, Integer lockVersion) {
        return cacheService.get(AuthCacheKey.flowGraphRowsKey("platform-edge", defId, lockVersion),
                key -> platformEdgeRepo.list(new LambdaQueryWrapper<PlatformFlowEdge>()
                        .eq(PlatformFlowEdge::getFlowDefinitionId, defId)
                        .orderByAsc(PlatformFlowEdge::getSortNo)), false);
    }

    private List<TenantFlowExecution> loadTenantExecutions(Long defId, Integer lockVersion) {
        return cacheService.get(AuthCacheKey.flowGraphRowsKey("tenant-execution", defId, lockVersion),
                key -> tenantExecRepo.list(new LambdaQueryWrapper<TenantFlowExecution>()
                        .eq(TenantFlowExecution::getFlowDefinitionId, defId)
                        .orderByAsc(TenantFlowExecution::getId)), false);
    }

    private List<TenantFlowEdge> loadTenantEdges(Long defId, Integer lockVersion) {
        return cacheService.get(AuthCacheKey.flowGraphRowsKey("tenant-edge", defId, lockVersion),
                key -> tenantEdgeRepo.list(new LambdaQueryWrapper<TenantFlowEdge>()
                        .eq(TenantFlowEdge::getFlowDefinitionId, defId)
                        .orderByAsc(TenantFlowEdge::getSortNo)), false);
    }

    private List<FlowEdge> platformEdgesToFlowEdges(List<PlatformFlowExecution> executions, List<?> rawEdges) {
        List<PlatformFlowEdge> edges = new ArrayList<PlatformFlowEdge>();
        if (rawEdges != null) {
            for (Object edge : rawEdges) edges.add((PlatformFlowEdge) edge);
        }
        return edgesToFlowEdges(edges, new StoredEdgeReader<PlatformFlowEdge>() {
            @Override
            public Long id(PlatformFlowEdge edge) {
                return edge.getId();
            }

            @Override
            public String source(PlatformFlowEdge edge) {
                return edge.getSourceFlowNodeKey();
            }

            @Override
            public String target(PlatformFlowEdge edge) {
                return edge.getTargetFlowNodeKey();
            }

            @Override
            public String outcome(PlatformFlowEdge edge) {
                return edge.getOutcome();
            }

            @Override
            public String routeDirective(PlatformFlowEdge edge) {
                return edge.getRouteDirective();
            }
        });
    }

    private List<FlowEdge> tenantEdgesToFlowEdges(List<TenantFlowExecution> executions, List<?> rawEdges) {
        List<TenantFlowEdge> edges = new ArrayList<TenantFlowEdge>();
        if (rawEdges != null) {
            for (Object edge : rawEdges) edges.add((TenantFlowEdge) edge);
        }
        return edgesToFlowEdges(edges, new StoredEdgeReader<TenantFlowEdge>() {
            @Override
            public Long id(TenantFlowEdge edge) {
                return edge.getId();
            }

            @Override
            public String source(TenantFlowEdge edge) {
                return edge.getSourceFlowNodeKey();
            }

            @Override
            public String target(TenantFlowEdge edge) {
                return edge.getTargetFlowNodeKey();
            }

            @Override
            public String outcome(TenantFlowEdge edge) {
                return edge.getOutcome();
            }

            @Override
            public String routeDirective(TenantFlowEdge edge) {
                return edge.getRouteDirective();
            }
        });
    }

    private <G> List<FlowEdge> edgesToFlowEdges(List<G> edges, StoredEdgeReader<G> edgeReader) {
        if (edges == null || edges.isEmpty()) return Collections.emptyList();
        List<FlowEdge> result = new ArrayList<FlowEdge>();
        for (G edge : edges) {
            String source = edgeReader.source(edge);
            String target = edgeReader.target(edge);
            if (source == null || source.trim().isEmpty()) {
                throw new IllegalStateException("Flow edge references no source flowNodeKey: " + edgeReader.id(edge));
            }
            try {
                result.add(new FlowEdge(FlowGraphIdentifier.edge(String.valueOf(edgeReader.id(edge))), source,
                        FlowOutcome.of(edgeReader.outcome(edge)), target, false,
                        routeDirective(edgeReader.routeDirective(edge))));
            } catch (IllegalArgumentException e) {
                throw new IllegalStateException("Invalid stored Flow edge: " + edgeReader.id(edge), e);
            }
        }
        return result;
    }

    private static String flowNodeKey(String key, Long id) {
        return key == null || key.trim().isEmpty() ? "legacy-" + id : key;
    }

    /**
     * 执行转换器。
     *
     * @author zhouxinlei
     * @since 2026-08-02
     */
    @FunctionalInterface
    private interface ExecutionConverter<E> {
        /**
         * 转换。
         *
         * @param exec exec参数
         * @return 处理结果
         */
        FlowExecution convert(E exec);
    }

    /**
     * 连线转换器。
     *
     * @author zhouxinlei
     * @since 2026-08-02
     */
    @FunctionalInterface
    private interface EdgeConverter<E> {
        /**
         * 转换。
         *
         * @param executions 执行参数
         * @param edges      连线参数
         * @return 结果列表，无匹配记录时为空
         */
        List<FlowEdge> convert(List<E> executions, List<?> edges);
    }

    /**
     * Stored连线Reader。
     *
     * @author zhouxinlei
     * @since 2026-08-02
     */
    private interface StoredEdgeReader<E> {
        /**
         * ID。
         *
         * @param edge 连线参数
         * @return 受影响行数
         */
        Long id(E edge);

        /**
         * 来源。
         *
         * @param edge 连线参数
         * @return 字符串结果
         */
        String source(E edge);

        /**
         * 目标。
         *
         * @param edge 连线参数
         * @return 字符串结果
         */
        String target(E edge);

        /**
         * 结果。
         *
         * @param edge 连线参数
         * @return 字符串结果
         */
        String outcome(E edge);

        /**
         * 路由指令。
         *
         * @param edge 连线参数
         * @return 字符串结果
         */
        String routeDirective(E edge);
    }

    private static FlowRouteDirective routeDirective(String value) {
        return value == null || value.trim().isEmpty()
                ? null : FlowRouteDirective.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
    }
}
