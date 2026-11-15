package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowAccessGuard;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphViewMode;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowGroupRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowSelectionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowEdge;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowGroup;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowEdge;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowExecution;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowGroup;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import org.springframework.stereotype.Service;

/**
 * Flow 图的只读查询边界。
 *
 * <p>这里刻意不映射 Execution.config：配置可能含运行时或凭据类信息，图查看只需任务标识、条件和要求。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@Service
@RequiredArgsConstructor
public class FlowGraphQueryService {

    private final PlatformFlowDefinitionRepository platformDefinitionRepository;
    private final PlatformFlowExecutionRepository platformExecutionRepository;
    private final PlatformFlowEdgeRepository platformEdgeRepository;
    private final TenantFlowDefinitionRepository tenantDefinitionRepository;
    private final TenantFlowExecutionRepository tenantExecutionRepository;
    private final TenantFlowEdgeRepository tenantEdgeRepository;
    private final TenantFlowSelectionRepository tenantSelectionRepository;
    private final PlatformFlowGroupRepository platformFlowGroupRepository;
    private final TenantFlowGroupRepository tenantFlowGroupRepository;
    private final FlowTaskRegistry taskRegistry;
    private final FlowGraphComposer flowGraphComposer;

    /**
     * 平台版本图。
     *
     * @param flowKey 流程键参数
     * @param version 版本号
     * @return 结果对象
     */
    public FlowGraphVO platformVersionGraph(String flowKey, Integer version) {
        return platformVersionGraph(flowKey, version, FlowGraphViewMode.RUNTIME);
    }

    /**
     * 平台版本图。
     *
     * @param flowKey  流程键参数
     * @param version  版本号
     * @param viewMode viewMode参数
     * @return 结果对象
     */
    public FlowGraphVO platformVersionGraph(String flowKey, Integer version, FlowGraphViewMode viewMode) {
        PlatformFlowDefinition definition = platformDefinitionRepository.getOne(
                new LambdaQueryWrapper<PlatformFlowDefinition>()
                        .eq(PlatformFlowDefinition::getFlowKey, flowKey)
                        .eq(PlatformFlowDefinition::getVersion, version));
        ArgumentAssert.notNull(definition, "平台 Flow 版本不存在");
        return platformGraph(definition, "PLATFORM_VERSION", viewMode);
    }

    /**
     * 平台草稿图。
     *
     * @param draftId 草稿ID
     * @return 结果对象
     */
    public FlowGraphVO platformDraftGraph(Long draftId) {
        return platformDraftGraph(draftId, FlowGraphViewMode.RUNTIME);
    }

    /**
     * 平台草稿图。
     *
     * @param draftId  草稿ID
     * @param viewMode viewMode参数
     * @return 结果对象
     */
    public FlowGraphVO platformDraftGraph(Long draftId, FlowGraphViewMode viewMode) {
        PlatformFlowDefinition definition = platformDefinitionRepository.getById(draftId);
        ArgumentAssert.notNull(definition, "平台 Flow 草稿不存在");
        ArgumentAssert.isTrue("DRAFT".equals(definition.getStatus()), "该 Flow 不是草稿");
        return platformGraph(definition, "PLATFORM_DRAFT", viewMode);
    }

    /**
     * 解析d租户图。
     *
     * @param tenantId 租户ID
     * @param flowType 流程类型参数
     * @return 结果对象
     */
    public FlowGraphVO resolvedTenantGraph(String tenantId, String flowType) {
        TenantFlowSelection selection = tenantSelectionRepository.getOne(
                new LambdaQueryWrapper<TenantFlowSelection>()
                        .eq(TenantFlowSelection::getTenantId, tenantId)
                        .eq(TenantFlowSelection::getFlowType, flowType));
        if (selection != null && "CUSTOM".equals(selection.getSelectionMode())
                && !isBlank(selection.getCustomFlowKey())) {
            TenantFlowDefinition custom = tenantDefinitionRepository.getOne(
                    new LambdaQueryWrapper<TenantFlowDefinition>()
                            .eq(TenantFlowDefinition::getTenantId, tenantId)
                            .eq(TenantFlowDefinition::getFlowKey, selection.getCustomFlowKey())
                            .eq(TenantFlowDefinition::getStatus, "PUBLISHED")
                            .eq(TenantFlowDefinition::getCurrentPublished, true)
                            .eq(TenantFlowDefinition::getEnabled, true));
            ArgumentAssert.notNull(custom, "租户自定义 Flow 不存在或未发布");
            return tenantGraph(custom, "TENANT_CUSTOM");
        }
        PlatformFlowDefinition inherited = platformDefinitionRepository.getOne(
                new LambdaQueryWrapper<PlatformFlowDefinition>()
                        .eq(PlatformFlowDefinition::getFlowType, flowType)
                        .eq(PlatformFlowDefinition::getStatus, "PUBLISHED")
                        .eq(PlatformFlowDefinition::getCurrentPublished, true)
                        .eq(PlatformFlowDefinition::getEnabled, true));
        ArgumentAssert.notNull(inherited, "平台默认 Flow 不存在或未发布");
        return platformGraph(inherited, "PLATFORM_INHERITED", FlowGraphViewMode.RUNTIME);
    }

    /**
     * 租户草稿图。
     *
     * @param tenantId 租户ID
     * @param draftId  草稿ID
     * @return 结果对象
     */
    public FlowGraphVO tenantDraftGraph(String tenantId, Long draftId) {
        TenantFlowDefinition definition = tenantDefinitionRepository.getById(draftId);
        ArgumentAssert.notNull(definition, "租户 Flow 草稿不存在");
        assertTenantContext(tenantId, definition.getTenantId());
        ArgumentAssert.isTrue("DRAFT".equals(definition.getStatus()), "该 Flow 不是草稿");
        return tenantGraph(definition, "TENANT_DRAFT");
    }

    /**
     * Must be called before resolving a tenant graph.  Keeping this guard before repository access makes the
     * authorization property observable in tests and prevents an ID enumeration side channel.
     *
     * <p>规则实现收敛在 {@link TenantFlowAccessGuard}，与一次性摘要重算工具共用同一份判定。</p>
     *
     * @param requestedTenantId requested租户ID
     * @param contextTenantId   上下文租户ID
     */
    public void assertTenantContext(String requestedTenantId, String contextTenantId) {
        TenantFlowAccessGuard.assertTenantContext(requestedTenantId, contextTenantId);
    }

    private FlowGraphVO platformGraph(PlatformFlowDefinition definition, String source,
                                      FlowGraphViewMode viewMode) {
        List<PlatformFlowExecution> executions = platformExecutionRepository.list(
                new LambdaQueryWrapper<PlatformFlowExecution>()
                        .eq(PlatformFlowExecution::getFlowDefinitionId, definition.getId())
                        .orderByAsc(PlatformFlowExecution::getId));
        List<PlatformFlowEdge> edges = platformEdgeRepository.list(
                new LambdaQueryWrapper<PlatformFlowEdge>()
                        .eq(PlatformFlowEdge::getFlowDefinitionId, definition.getId())
                        .orderByAsc(PlatformFlowEdge::getSortNo));
        return flowGraphComposer.compose(definition.getFlowKey(), definition.getFlowType(), definition.getVersion(),
                definition.getStatus(), source, platformExecutionViews(executions),
                platformEdgeViews(edges, executions), platformGroupViews(definition.getId()),
                viewMode == null ? FlowGraphViewMode.RUNTIME : viewMode);
    }

    private FlowGraphVO tenantGraph(TenantFlowDefinition definition, String source) {
        List<TenantFlowExecution> executions = tenantExecutionRepository.list(
                new LambdaQueryWrapper<TenantFlowExecution>()
                        .eq(TenantFlowExecution::getFlowDefinitionId, definition.getId())
                        .orderByAsc(TenantFlowExecution::getId));
        List<TenantFlowEdge> edges = tenantEdgeRepository.list(
                new LambdaQueryWrapper<TenantFlowEdge>()
                        .eq(TenantFlowEdge::getFlowDefinitionId, definition.getId())
                        .orderByAsc(TenantFlowEdge::getSortNo));
        return flowGraphComposer.compose(definition.getFlowKey(), definition.getFlowType(), definition.getVersion(),
                definition.getStatus(), source, tenantExecutionViews(executions),
                tenantEdgeViews(edges, executions), tenantGroupViews(definition.getId()));
    }

    /**
     * 读取平台组定义，按展示顺序投影为组视图。
     */
    private List<FlowGraphComposer.GroupView> platformGroupViews(Long flowDefinitionId) {
        List<PlatformFlowGroup> groups = platformFlowGroupRepository.list(
                new LambdaQueryWrapper<PlatformFlowGroup>()
                        .eq(PlatformFlowGroup::getFlowDefinitionId, flowDefinitionId)
                        .orderByAsc(PlatformFlowGroup::getSortNo));
        List<FlowGraphComposer.GroupView> result = new ArrayList<FlowGraphComposer.GroupView>();
        for (PlatformFlowGroup group : groups) {
            result.add(new FlowGraphComposer.GroupView(group.getGroupKey(), group.getGroupType(),
                    group.getRequirement(), group.getConditionEvaluatorId(), group.getParentGroupKey(),
                    splitMembers(group.getMemberFlowNodeKeys())));
        }
        return result;
    }

    /**
     * 读取租户组定义，按展示顺序投影为组视图。
     */
    private List<FlowGraphComposer.GroupView> tenantGroupViews(Long flowDefinitionId) {
        List<TenantFlowGroup> groups = tenantFlowGroupRepository.list(
                new LambdaQueryWrapper<TenantFlowGroup>()
                        .eq(TenantFlowGroup::getFlowDefinitionId, flowDefinitionId)
                        .orderByAsc(TenantFlowGroup::getSortNo));
        List<FlowGraphComposer.GroupView> result = new ArrayList<FlowGraphComposer.GroupView>();
        for (TenantFlowGroup group : groups) {
            result.add(new FlowGraphComposer.GroupView(group.getGroupKey(), group.getGroupType(),
                    group.getRequirement(), group.getConditionEvaluatorId(), group.getParentGroupKey(),
                    splitMembers(group.getMemberFlowNodeKeys())));
        }
        return result;
    }

    /**
     * 拆分有序成员列表；空值返回空列表，不返回 null 以免前端再判空。
     */
    private static List<String> splitMembers(String memberFlowNodeKeys) {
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

    private List<FlowGraphComposer.ExecutionView> platformExecutionViews(List<PlatformFlowExecution> executions) {
        List<FlowGraphComposer.ExecutionView> result = new ArrayList<>();
        if (executions != null) {
            for (PlatformFlowExecution execution : executions) {
                result.add(new FlowGraphComposer.ExecutionView(flowNodeKey(execution.getFlowNodeKey(), execution.getId()), execution.getTaskId(),
                        execution.getRequirement(), execution.getConditionEvaluatorId()));
            }
        }
        return result;
    }

    private List<FlowGraphComposer.ExecutionView> tenantExecutionViews(List<TenantFlowExecution> executions) {
        List<FlowGraphComposer.ExecutionView> result = new ArrayList<>();
        if (executions != null) {
            for (TenantFlowExecution execution : executions) {
                result.add(new FlowGraphComposer.ExecutionView(flowNodeKey(execution.getFlowNodeKey(), execution.getId()), execution.getTaskId(),
                        execution.getRequirement(), execution.getConditionEvaluatorId()));
            }
        }
        return result;
    }

    private List<FlowGraphComposer.EdgeView> platformEdgeViews(List<PlatformFlowEdge> edges,
                                                               List<PlatformFlowExecution> executions) {
        List<FlowGraphComposer.EdgeView> result = new ArrayList<>();
        if (edges != null) {
            for (PlatformFlowEdge edge : edges) {
                result.add(new FlowGraphComposer.EdgeView(String.valueOf(edge.getId()),
                        edge.getSourceFlowNodeKey(), edge.getTargetFlowNodeKey(),
                        edge.getOutcome(), edge.getLabel(), false, edge.getRouteDirective()));
            }
        }
        return result;
    }

    private List<FlowGraphComposer.EdgeView> tenantEdgeViews(List<TenantFlowEdge> edges,
                                                             List<TenantFlowExecution> executions) {
        List<FlowGraphComposer.EdgeView> result = new ArrayList<>();
        if (edges != null) {
            for (TenantFlowEdge edge : edges) {
                result.add(new FlowGraphComposer.EdgeView(String.valueOf(edge.getId()),
                        edge.getSourceFlowNodeKey(), edge.getTargetFlowNodeKey(),
                        edge.getOutcome(), edge.getLabel(), false, edge.getRouteDirective()));
            }
        }
        return result;
    }

    private static String flowNodeKey(String key, Long id) {
        ArgumentAssert.isTrue(!isBlank(key), "Flow Execution 缺少 flowNodeKey");
        return key;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
