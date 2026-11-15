package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowEventType;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowListVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowVersionVO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowEdge;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowGroup;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.FlowPublicationSecurityAuditPublisher;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.when;

/**
 * 平台流程管理服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-08
 */
class PlatformFlowAdministrationServiceTest {

    @BeforeAll
    static void initializeMybatisPlusEntityMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                PlatformFlowDefinition.class);
    }

    @Test
    void listsFlowsWithTranslatedTypeAndStatusText() {
        PlatformFlowDefinitionRepository definitionRepository = mock(PlatformFlowDefinitionRepository.class);
        when(definitionRepository.list(any())).thenReturn(Arrays.asList(
                definition(3L, "RETIRED"), definition(2L, "DRAFT"), definition(1L, "PUBLISHED")));
        PlatformFlowAdministrationService service = new PlatformFlowAdministrationService(
                definitionRepository,
                mock(PlatformFlowExecutionRepository.class),
                mock(PlatformFlowEdgeRepository.class),
                mock(com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository.class),
                mock(FlowContentHashCalculator.class),
                mock(FlowPublishValidator.class),
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()),
                mock(FlowEventOutboxPublisher.class),
                mock(FlowPublicationSecurityAuditPublisher.class),
                mock(FlowMetricsRecorder.class),
                mock(FlowGraphQueryService.class),
                mock(FlowTopologyCompilationService.class),
                mock(FlowDraftImpactAnalyzer.class), new RequestContextCurrentSubjectProvider());

        List<PlatformFlowListVO> result = service.listPlatformFlows();

        assertEquals(1, result.size());
        PlatformFlowListVO group = result.get(0);
        assertEquals("browser", group.getFlowType());
        assertEquals("浏览器授权登录", group.getFlowTypeName());
        assertEquals("已发布", group.getPublished().getStatusName());
        assertEquals("草稿", group.getDrafts().get(0).getStatusName());
        assertEquals("已退役", group.getRetired().get(0).getStatusName());
        assertNull(group.getPublished().getDescription());
    }

    @Test
    void listsVersionHistoryWithStatusText() {
        PlatformFlowDefinitionRepository definitionRepository = mock(PlatformFlowDefinitionRepository.class);
        when(definitionRepository.list(any())).thenReturn(Collections.singletonList(definition(2L, "DRAFT")));
        PlatformFlowAdministrationService service = new PlatformFlowAdministrationService(
                definitionRepository,
                mock(PlatformFlowExecutionRepository.class),
                mock(PlatformFlowEdgeRepository.class),
                mock(com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository.class),
                mock(FlowContentHashCalculator.class),
                mock(FlowPublishValidator.class),
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()),
                mock(FlowEventOutboxPublisher.class),
                mock(FlowPublicationSecurityAuditPublisher.class),
                mock(FlowMetricsRecorder.class),
                mock(FlowGraphQueryService.class),
                mock(FlowTopologyCompilationService.class),
                mock(FlowDraftImpactAnalyzer.class), new RequestContextCurrentSubjectProvider());

        List<PlatformFlowVersionVO> result = service.getVersionHistory("browser-default");

        assertEquals(1, result.size());
        assertEquals("草稿", result.get(0).getStatusName());
    }

    @Test
    void publishDraftAtomicallyMovesCurrentPublishedPointer() {
        PlatformFlowDefinitionRepository definitionRepository = mock(PlatformFlowDefinitionRepository.class);
        PlatformFlowExecutionRepository executionRepository = mock(PlatformFlowExecutionRepository.class);
        PlatformFlowEdgeRepository edgeRepository = mock(PlatformFlowEdgeRepository.class);
        FlowPublishValidator publishValidator = mock(FlowPublishValidator.class);
        FlowEventOutboxPublisher eventPublisher = mock(FlowEventOutboxPublisher.class);
        FlowPublicationSecurityAuditPublisher auditPublisher = mock(FlowPublicationSecurityAuditPublisher.class);
        PlatformFlowAdministrationService service = new PlatformFlowAdministrationService(
                definitionRepository, executionRepository, edgeRepository,
                mock(com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository.class),
                new FlowContentHashCalculator(),
                publishValidator, new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()),
                eventPublisher, auditPublisher,
                new FlowMetricsRecorder(), mock(FlowGraphQueryService.class),
                mock(FlowTopologyCompilationService.class), mock(FlowDraftImpactAnalyzer.class), new RequestContextCurrentSubjectProvider());
        PlatformFlowDefinition draft = definition(20L, "DRAFT").setVersion(2);
        PlatformFlowDefinition current = definition(10L, "PUBLISHED").setVersion(1).setEnabled(false);
        PlatformFlowExecution execution = new PlatformFlowExecution().setId(1L).setFlowDefinitionId(20L)
                .setFlowNodeKey("identity").setTaskId("identity").setRequirement("REQUIRED");
        PlatformFlowEdge edge = new PlatformFlowEdge().setId(2L).setFlowDefinitionId(20L)
                .setSourceFlowNodeKey("identity").setTargetFlowNodeKey(null)
                .setRouteDirective("TERMINATE").setOutcome("SUCCESS").setSortNo(10);
        when(definitionRepository.getById(20L)).thenReturn(draft);
        when(definitionRepository.getOne(any(Wrapper.class))).thenReturn(current);
        when(executionRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(execution));
        when(edgeRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(edge));
        when(publishValidator.validate(anyString(), anyList(), anyList())).thenReturn(
                new FlowPublishValidator.ValidationResult(true, Collections.emptyList(),
                        Collections.emptyList()));
        when(definitionRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);

        Map<String, Object> result = service.publishDraft(20L, 0);

        assertEquals("PUBLISHED", result.get("status"));
        ArgumentCaptor<LambdaUpdateWrapper<PlatformFlowDefinition>> updates = updateCaptor();
        verify(definitionRepository, times(2)).update(updates.capture());
        assertTrue(updates.getAllValues().get(0).getSqlSet().contains("current_published"));
        assertTrue(updates.getAllValues().get(1).getSqlSet().contains("current_published"));
        assertTrue(updates.getAllValues().get(0).getParamNameValuePairs().containsValue(null));
        assertTrue(updates.getAllValues().get(1).getParamNameValuePairs().containsValue(Boolean.TRUE));
        verify(eventPublisher).publish(eq(FlowEventType.PLATFORM_FLOW_PUBLISHED), eq(null),
                eq("browser-default"), anyMap());
    }

    @Test
    @SuppressWarnings("unchecked")
    void draftGraphSavePersistsCompiledEdgesWithoutRetiredActionColumn() {
        PlatformFlowDefinitionRepository definitionRepository = mock(PlatformFlowDefinitionRepository.class);
        PlatformFlowExecutionRepository executionRepository = mock(PlatformFlowExecutionRepository.class);
        PlatformFlowEdgeRepository edgeRepository = mock(PlatformFlowEdgeRepository.class);
        FlowTopologyCompilationService topologyCompilationService = mock(FlowTopologyCompilationService.class);
        FlowPublishValidator publishValidator = mock(FlowPublishValidator.class);
        PlatformFlowAdministrationService service = new PlatformFlowAdministrationService(
                definitionRepository, executionRepository, edgeRepository,
                mock(com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository.class),
                new FlowContentHashCalculator(), publishValidator,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()),
                mock(FlowEventOutboxPublisher.class), mock(FlowPublicationSecurityAuditPublisher.class),
                new FlowMetricsRecorder(), mock(FlowGraphQueryService.class),
                topologyCompilationService, mock(FlowDraftImpactAnalyzer.class), new RequestContextCurrentSubjectProvider());
        PlatformFlowDefinition draft = definition(20L, "DRAFT");
        when(definitionRepository.getById(20L)).thenReturn(draft);
        when(executionRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(
                draftExecution(1L, 20L, "verification-a")));
        when(edgeRepository.list(any(Wrapper.class))).thenReturn(Collections.emptyList());
        when(topologyCompilationService.compile(anyString(), anyList()))
                .thenReturn(FlowTopologyCompilationService.CompileResult.of(
                        Collections.singletonList(compiledEdgeMap("verification-a", null, "NEXT", "TERMINATE")),
                        Collections.singletonList("verification-a")));
        when(publishValidator.validate(anyString(), anyList(), anyList()))
                .thenReturn(new FlowPublishValidator.ValidationResult(true,
                        Collections.emptyList(), Collections.emptyList()));
        when(publishValidator.validateSystemRequiredTasks(anyString(), anyList()))
                .thenReturn(Collections.emptyList());
        when(definitionRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);

        FlowDraftGraphUpdateDTO graph = new FlowDraftGraphUpdateDTO();
        graph.setLockVersion(0);
        graph.setDisplayName("浏览器登录");
        graph.setDescription("desc");
        graph.setExecutions(Collections.singletonList(draftExecutionMap("verification-a")));

        service.updateDraftGraph(20L, graph);

        ArgumentCaptor<PlatformFlowEdge> savedEdges = ArgumentCaptor.forClass(PlatformFlowEdge.class);
        verify(edgeRepository).save(savedEdges.capture());
        assertEquals("NEXT", savedEdges.getValue().getRouteDirective());
        assertEquals(Integer.valueOf(10), savedEdges.getValue().getSortNo());
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateDraftGraphPersistsExplicitGroupsWithMemberOrder() {
        PlatformFlowDefinitionRepository definitionRepository = mock(PlatformFlowDefinitionRepository.class);
        PlatformFlowExecutionRepository executionRepository = mock(PlatformFlowExecutionRepository.class);
        PlatformFlowEdgeRepository edgeRepository = mock(PlatformFlowEdgeRepository.class);
        com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository groupRepository =
                mock(com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository.class);
        FlowTopologyCompilationService topologyCompilationService = mock(FlowTopologyCompilationService.class);
        FlowPublishValidator publishValidator = mock(FlowPublishValidator.class);
        PlatformFlowAdministrationService service = new PlatformFlowAdministrationService(
                definitionRepository, executionRepository, edgeRepository, groupRepository,
                new FlowContentHashCalculator(), publishValidator,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()),
                mock(FlowEventOutboxPublisher.class), mock(FlowPublicationSecurityAuditPublisher.class),
                new FlowMetricsRecorder(), mock(FlowGraphQueryService.class),
                topologyCompilationService, mock(FlowDraftImpactAnalyzer.class), new RequestContextCurrentSubjectProvider());
        PlatformFlowDefinition draft = definition(20L, "DRAFT");
        PlatformFlowExecution first = draftExecution(1L, 20L, "verification-a");
        PlatformFlowExecution second = draftExecution(2L, 20L, "verification-b");
        when(definitionRepository.getById(20L)).thenReturn(draft);
        when(executionRepository.list(any(Wrapper.class))).thenReturn(Arrays.asList(first, second));
        when(topologyCompilationService.compile(anyString(), anyList()))
                .thenReturn(FlowTopologyCompilationService.CompileResult.of(
                        Collections.emptyList(), Arrays.asList("verification-a", "verification-b")));
        when(publishValidator.validate(anyString(), anyList(), anyList()))
                .thenReturn(new FlowPublishValidator.ValidationResult(true,
                        Collections.emptyList(), Collections.emptyList()));
        when(publishValidator.validateSystemRequiredTasks(anyString(), anyList()))
                .thenReturn(Collections.emptyList());
        when(definitionRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);

        FlowDraftGraphUpdateDTO graph = new FlowDraftGraphUpdateDTO();
        graph.setLockVersion(0);
        graph.setDisplayName("浏览器登录");
        graph.setDescription("desc");
        graph.setExecutions(Arrays.asList(
                draftExecutionMap("verification-a"), draftExecutionMap("verification-b")));
        graph.setGroups(Collections.singletonList(group("second-factor", "GROUP", "ALTERNATIVE",
                Arrays.asList("verification-a", "verification-b"), null)));

        service.updateDraftGraph(20L, graph);

        ArgumentCaptor<PlatformFlowGroup> groups = ArgumentCaptor.forClass(PlatformFlowGroup.class);
        verify(groupRepository).save(groups.capture());
        assertEquals("second-factor", groups.getValue().getGroupKey());
        assertEquals("ALTERNATIVE", groups.getValue().getRequirement());
        // 成员顺序必须与提交顺序一致
        assertEquals("verification-a,verification-b", groups.getValue().getMemberFlowNodeKeys());
        verify(groupRepository).remove(any(Wrapper.class));
        // T1-2：单次保存只编译一次提交集；结果边复用同一次编译产物，不再对持久化读回集重复编译。
        verify(topologyCompilationService, times(1)).compile(anyString(), anyList());
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateDraftGraphRejectsGroupMemberMissingFromGraph() {
        PlatformFlowDefinitionRepository definitionRepository = mock(PlatformFlowDefinitionRepository.class);
        PlatformFlowExecutionRepository executionRepository = mock(PlatformFlowExecutionRepository.class);
        PlatformFlowEdgeRepository edgeRepository = mock(PlatformFlowEdgeRepository.class);
        com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository groupRepository =
                mock(com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository.class);
        FlowTopologyCompilationService topologyCompilationService = mock(FlowTopologyCompilationService.class);
        FlowPublishValidator publishValidator = mock(FlowPublishValidator.class);
        PlatformFlowAdministrationService service = new PlatformFlowAdministrationService(
                definitionRepository, executionRepository, edgeRepository, groupRepository,
                new FlowContentHashCalculator(), publishValidator,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()),
                mock(FlowEventOutboxPublisher.class), mock(FlowPublicationSecurityAuditPublisher.class),
                new FlowMetricsRecorder(), mock(FlowGraphQueryService.class),
                topologyCompilationService, mock(FlowDraftImpactAnalyzer.class), new RequestContextCurrentSubjectProvider());
        when(definitionRepository.getById(20L)).thenReturn(definition(20L, "DRAFT"));
        when(executionRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(
                draftExecution(1L, 20L, "verification-a")));
        when(topologyCompilationService.compile(anyString(), anyList()))
                .thenReturn(FlowTopologyCompilationService.CompileResult.of(
                        Collections.emptyList(), Collections.singletonList("verification-a")));
        when(publishValidator.validate(anyString(), anyList(), anyList()))
                .thenReturn(new FlowPublishValidator.ValidationResult(true,
                        Collections.emptyList(), Collections.emptyList()));
        when(publishValidator.validateSystemRequiredTasks(anyString(), anyList()))
                .thenReturn(Collections.emptyList());
        when(definitionRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);

        FlowDraftGraphUpdateDTO graph = new FlowDraftGraphUpdateDTO();
        graph.setLockVersion(0);
        graph.setExecutions(Collections.singletonList(draftExecutionMap("verification-a")));
        graph.setGroups(Collections.singletonList(group("second-factor", "GROUP", "ALTERNATIVE",
                Arrays.asList("verification-a", "missing"), null)));

        assertThrows(ArgumentException.class, () -> service.updateDraftGraph(20L, graph));
        verify(groupRepository, never()).save(any(PlatformFlowGroup.class));
    }

    private static PlatformFlowExecution draftExecution(Long id, Long definitionId, String flowNodeKey) {
        return new PlatformFlowExecution().setId(id).setFlowDefinitionId(definitionId)
                .setFlowNodeKey(flowNodeKey).setTaskId(flowNodeKey).setRequirement("ALTERNATIVE");
    }

    private static Map<String, Object> draftExecutionMap(String flowNodeKey) {
        Map<String, Object> value = new LinkedHashMap<String, Object>();
        value.put("flowNodeKey", flowNodeKey);
        value.put("taskId", flowNodeKey);
        value.put("requirement", "ALTERNATIVE");
        return value;
    }

    /**
     * 编译产物的结果边：只含语义字段，不再包含已退役的 action 镜像列。
     */
    private static Map<String, Object> compiledEdgeMap(String source, String target, String routeDirective,
                                                       String outcome) {
        Map<String, Object> value = new LinkedHashMap<String, Object>();
        value.put("sourceFlowNodeKey", source);
        value.put("targetFlowNodeKey", target);
        value.put("routeDirective", routeDirective);
        value.put("outcome", outcome);
        value.put("systemManaged", Boolean.TRUE);
        value.put("label", "结束（" + outcome + "）");
        return value;
    }

    private static Map<String, Object> group(String groupKey, String type, String requirement,
                                             List<String> members, String conditionEvaluatorId) {
        Map<String, Object> value = new LinkedHashMap<String, Object>();
        value.put("groupKey", groupKey);
        value.put("type", type);
        value.put("requirement", requirement);
        value.put("memberFlowNodeKeys", members);
        value.put("conditionEvaluatorId", conditionEvaluatorId);
        return value;
    }

    private static PlatformFlowDefinition definition(Long id, String status) {
        return new PlatformFlowDefinition()
                .setId(id)
                .setFlowKey("browser-default")
                .setFlowType("browser")
                .setVersion(id.intValue())
                .setStatus(status)
                .setEnabled(true)
                .setLockVersion(0);
    }

    /**
     * 发布闸门必须跑框架组规则：组诊断非空时不得切换 current_published。
     */
    @Test
    void publishDraftRejectsGroupsThatViolateFrameworkRules() {
        PlatformFlowDefinitionRepository definitionRepository = mock(PlatformFlowDefinitionRepository.class);
        PlatformFlowExecutionRepository executionRepository = mock(PlatformFlowExecutionRepository.class);
        PlatformFlowEdgeRepository edgeRepository = mock(PlatformFlowEdgeRepository.class);
        com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository groupRepository =
                mock(com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository.class);
        FlowPublishValidator publishValidator = mock(FlowPublishValidator.class);
        FlowTopologyCompilationService topologyCompilationService = mock(FlowTopologyCompilationService.class);
        PlatformFlowAdministrationService service = new PlatformFlowAdministrationService(
                definitionRepository, executionRepository, edgeRepository, groupRepository,
                new FlowContentHashCalculator(), publishValidator,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()),
                mock(FlowEventOutboxPublisher.class), mock(FlowPublicationSecurityAuditPublisher.class),
                new FlowMetricsRecorder(), mock(FlowGraphQueryService.class),
                topologyCompilationService, mock(FlowDraftImpactAnalyzer.class), new RequestContextCurrentSubjectProvider());
        when(definitionRepository.getById(20L)).thenReturn(definition(20L, "DRAFT"));
        when(executionRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(
                draftExecution(1L, 20L, "verification-a")));
        when(edgeRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(
                new PlatformFlowEdge().setId(2L).setFlowDefinitionId(20L)
                        .setSourceFlowNodeKey("verification-a").setTargetFlowNodeKey(null)
                        .setRouteDirective("TERMINATE").setOutcome("SUCCESS")
                        .setSortNo(10)));
        when(groupRepository.list(any(Wrapper.class))).thenReturn(Collections.singletonList(
                new PlatformFlowGroup().setId(3L).setFlowDefinitionId(20L).setGroupKey("second-factor")
                        .setGroupType("GROUP").setRequirement("ALTERNATIVE")
                        .setMemberFlowNodeKeys("verification-a,missing").setSortNo(0)));
        when(publishValidator.validate(anyString(), anyList(), anyList())).thenReturn(
                new FlowPublishValidator.ValidationResult(true, Collections.emptyList(),
                        Collections.emptyList()));
        FlowTopologyCompilationService.CompileResult rejected =
                FlowTopologyCompilationService.CompileResult.of(Collections.emptyList(),
                        Collections.emptyList());
        rejected.diagnostics().add("组成员不存在: missing");
        when(topologyCompilationService.compile(anyString(), anyList(), anyList())).thenReturn(rejected);

        ArgumentException error = assertThrows(ArgumentException.class, () -> service.publishDraft(20L, 0));

        assertTrue(error.getMessage().contains("组校验失败"), error.getMessage());
        verify(definitionRepository, never()).update(any(LambdaUpdateWrapper.class));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ArgumentCaptor<LambdaUpdateWrapper<PlatformFlowDefinition>> updateCaptor() {
        return ArgumentCaptor.forClass((Class) LambdaUpdateWrapper.class);
    }
}
