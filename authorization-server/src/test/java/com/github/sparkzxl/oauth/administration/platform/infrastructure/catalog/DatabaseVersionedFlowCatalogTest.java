package com.github.sparkzxl.oauth.administration.platform.infrastructure.catalog;

import com.github.sparkzxl.iam.flow.FlowSource;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.binding.FlowResolutionResult;
import com.github.sparkzxl.iam.flow.graph.FlowRouteDirective;
import java.util.*;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowContentHashCalculator;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowEdge;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 运行时 Catalog 必须保留失败语义并校验持久化内容摘要。
 *
 * @author zhouxinlei
 * @since 2026-08-05
 */
class DatabaseVersionedFlowCatalogTest {

    private final PlatformFlowDefinitionRepository definitions = mock(PlatformFlowDefinitionRepository.class);
    private final PlatformFlowExecutionRepository executions = mock(PlatformFlowExecutionRepository.class);
    private final PlatformFlowEdgeRepository edges = mock(PlatformFlowEdgeRepository.class);
    private final DatabaseVersionedFlowCatalog catalog = new DatabaseVersionedFlowCatalog(
            definitions, executions, edges,
            mock(com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository.class),
            mock(TenantFlowDefinitionRepository.class),
            mock(TenantFlowExecutionRepository.class), mock(TenantFlowEdgeRepository.class),
            mock(com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowGroupRepository.class),
            new FlowContentHashCalculator(),
            com.github.sparkzxl.oauth.administration.support.CacheServiceTestSupport.passThrough());

    /**
     * 进程内缓存的 Catalog：用于验证"同一 lockVersion 只读一次图行"。
     */
    private final DatabaseVersionedFlowCatalog cachedCatalog = new DatabaseVersionedFlowCatalog(
            definitions, executions, edges,
            mock(com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowGroupRepository.class),
            mock(TenantFlowDefinitionRepository.class),
            mock(TenantFlowExecutionRepository.class), mock(TenantFlowEdgeRepository.class),
            mock(com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowGroupRepository.class),
            new FlowContentHashCalculator(),
            com.github.sparkzxl.oauth.administration.support.CacheServiceTestSupport.inMemory());

    /**
     * C3-2 守卫：同一次授权交互里框架会解析两次 Flow；同一 (definitionId, lockVersion) 下
     * 图行（execution/edge）只允许读一次库。
     */
    @Test
    void repeatedResolutionReadsGraphRowsOncePerLockVersion() {
        PlatformFlowExecution password = execution(101L, "password");
        PlatformFlowEdge edge = edge(201L, "password", null, "SUCCESS", "NEXT");
        PlatformFlowDefinition definition = publishedDefinition("browser-default", 1).setLockVersion(1)
                .setContentHash(contentHash(Collections.singletonList(password), Collections.singletonList(edge)));
        when(definitions.list(any())).thenReturn(Collections.singletonList(definition));
        when(executions.list(any())).thenReturn(Collections.singletonList(password));
        when(edges.list(any())).thenReturn(Collections.singletonList(edge));

        assertTrue(cachedCatalog.loadPlatformDefault(FlowType.BROWSER).isResolved());
        assertTrue(cachedCatalog.loadPlatformDefault(FlowType.BROWSER).isResolved());

        verify(executions, times(1)).list(any());
        verify(edges, times(1)).list(any());
    }

    /**
     * C3-2 守卫：图内容变化（草稿保存/节点命令/发布都会让 lockVersion +1）必须换键重读，不得下发旧图。
     */
    @Test
    void lockVersionBumpTriggersFreshGraphRead() {
        PlatformFlowExecution password = execution(101L, "password");
        PlatformFlowEdge edge = edge(201L, "password", null, "SUCCESS", "NEXT");
        PlatformFlowDefinition first = publishedDefinition("browser-default", 1).setLockVersion(1)
                .setContentHash(contentHash(Collections.singletonList(password), Collections.singletonList(edge)));
        PlatformFlowDefinition second = publishedDefinition("browser-default", 1).setLockVersion(2)
                .setContentHash(contentHash(Collections.singletonList(password), Collections.singletonList(edge)));
        when(definitions.list(any())).thenReturn(Collections.singletonList(first), Collections.singletonList(second));
        when(executions.list(any())).thenReturn(Collections.singletonList(password));
        when(edges.list(any())).thenReturn(Collections.singletonList(edge));

        assertTrue(cachedCatalog.loadPlatformDefault(FlowType.BROWSER).isResolved());
        assertTrue(cachedCatalog.loadPlatformDefault(FlowType.BROWSER).isResolved());

        verify(executions, times(2)).list(any());
        verify(edges, times(2)).list(any());
    }

    @Test
    void loadsPersistedEdgesUsingStableFlowNodeKeys() {
        PlatformFlowExecution password = execution(101L, "password");
        PlatformFlowExecution mfa = execution(102L, "mfa");
        PlatformFlowEdge edge = edge(201L, "password", "mfa", "SUCCESS", "NEXT");
        when(definitions.list(any())).thenReturn(Collections.singletonList(publishedDefinition("browser-default", 1)
                .setContentHash(contentHash(Arrays.asList(password, mfa), Collections.singletonList(edge)))));
        when(executions.list(any())).thenReturn(Arrays.asList(password, mfa));
        when(edges.list(any())).thenReturn(Collections.singletonList(edge));

        FlowResolutionResult resolution = catalog.loadPlatformDefault(FlowType.BROWSER);

        assertTrue(resolution.isResolved());
        FlowResolutionResult.Resolved resolved = (FlowResolutionResult.Resolved) resolution;
        assertFalse(resolved.definition().edges().isEmpty());
        assertEquals("password", resolved.definition().edges().get(0).sourceFlowNodeKey());
        assertEquals("mfa", resolved.definition().edges().get(0).targetFlowNodeKey());
        assertEquals(FlowRouteDirective.NEXT, resolved.definition().edges().get(0).routeDirective());
    }

    @Test
    void preservesTerminalErrorRouteDirectiveForProtocolFailureHandling() {
        PlatformFlowExecution mfa = execution(102L, "mfa");
        PlatformFlowEdge edge = edge(202L, "mfa", null, "ERROR", "PROTOCOL_FAILURE");
        when(definitions.list(any())).thenReturn(Collections.singletonList(publishedDefinition("browser-default", 1)
                .setContentHash(contentHash(Collections.singletonList(mfa), Collections.singletonList(edge)))));
        when(executions.list(any())).thenReturn(Collections.singletonList(mfa));
        when(edges.list(any())).thenReturn(Collections.singletonList(edge));

        FlowResolutionResult resolution = catalog.loadPlatformDefault(FlowType.BROWSER);

        assertTrue(resolution.isResolved());
        assertEquals(FlowRouteDirective.PROTOCOL_FAILURE,
                ((FlowResolutionResult.Resolved) resolution).definition().edges().get(0).routeDirective());
    }

    /**
     * 结果边 action 列退役后（0036 已删列）的核心不变量：摘要只由 route_directive/outcome 等语义
     * 字段决定，一次性重算入口写出的 {@code content_hash} 必须被门禁接受；边表已无 action 列，
     * 任何该列的残留映射都会让这里失败。
     */
    @Test
    void acceptsRecalculatedHashForEdgesWithoutRetiredActionColumn() {
        PlatformFlowExecution password = execution(101L, "password");
        PlatformFlowEdge edge = edge(201L, "password", null, "SUCCESS", "NEXT");
        when(executions.list(any())).thenReturn(Collections.singletonList(password));
        when(edges.list(any())).thenReturn(Collections.singletonList(edge));

        PlatformFlowDefinition definition = publishedDefinition("browser-default", 1);
        definition.setContentHash(catalog.calculatePlatformContentHash(definition));
        when(definitions.list(any())).thenReturn(Collections.singletonList(definition));

        FlowResolutionResult resolution = catalog.loadPlatformDefault(FlowType.BROWSER);

        assertTrue(resolution.isResolved(), "已重算的摘要必须通过运行期门禁");
        assertEquals(definition.getContentHash(),
                ((FlowResolutionResult.Resolved) resolution).definitionHash());
    }

    @Test
    void rejectsPublishedDefinitionsWithoutExplicitEdgesInsteadOfFallingBackToLinearExecution() {
        PlatformFlowExecution password = execution(101L, "password");
        when(definitions.list(any())).thenReturn(Collections.singletonList(publishedDefinition("browser-default", 1)));
        when(executions.list(any())).thenReturn(Collections.singletonList(password));
        when(edges.list(any())).thenReturn(Collections.emptyList());

        FlowResolutionResult resolution = catalog.loadPlatformDefault(FlowType.BROWSER);

        assertInstanceOf(FlowResolutionResult.Invalid.class, resolution);
        assertEquals(FlowResolutionResult.CODE_INVALID, resolution.errorCode());
    }

    @Test
    void rejectsStoredDefinitionHashMismatch() {
        PlatformFlowExecution password = execution(101L, "password");
        PlatformFlowEdge edge = edge(203L, "password", null, "SUCCESS", "NEXT");
        when(definitions.getOne(any())).thenReturn(publishedDefinition("browser-default", 2)
                .setContentHash("tampered"));
        when(executions.list(any())).thenReturn(Collections.singletonList(password));
        when(edges.list(any())).thenReturn(Collections.singletonList(edge));

        FlowResolutionResult resolution = catalog.loadByVersion(
                FlowSource.PLATFORM_DEFAULT, "browser-default", 2);

        assertEquals(FlowResolutionResult.CODE_DEFINITION_HASH_MISMATCH, resolution.errorCode());
        assertFalse(resolution.isResolved());
    }

    @Test
    void rejectsMultiplePublishedPlatformDefaults() {
        when(definitions.list(any())).thenReturn(Arrays.asList(
                publishedDefinition("browser-a", 1), publishedDefinition("browser-b", 2)));

        FlowResolutionResult resolution = catalog.loadPlatformDefault(FlowType.BROWSER);

        assertEquals(FlowResolutionResult.CODE_AMBIGUOUS, resolution.errorCode());
    }

    @Test
    void propagatesDatabaseFailureAsUnavailable() {
        when(definitions.list(any())).thenThrow(new DataAccessResourceFailureException("database unavailable"));

        FlowResolutionResult resolution = catalog.loadPlatformDefault(FlowType.BROWSER);

        assertEquals(FlowResolutionResult.CODE_UNAVAILABLE, resolution.errorCode());
    }

    private static PlatformFlowDefinition publishedDefinition(String flowKey, int version) {
        return new PlatformFlowDefinition().setId(10L).setFlowKey(flowKey).setFlowType("browser")
                .setVersion(version).setEnabled(true).setStatus("PUBLISHED");
    }

    private static PlatformFlowExecution execution(Long id, String key) {
        return new PlatformFlowExecution().setId(id).setFlowDefinitionId(10L).setFlowNodeKey(key)
                .setTaskId(key).setRequirement("REQUIRED");
    }

    private static PlatformFlowEdge edge(Long id, String source, String target,
                                         String outcome, String directive) {
        return new PlatformFlowEdge().setId(id).setFlowDefinitionId(10L)
                .setSourceFlowNodeKey(source).setTargetFlowNodeKey(target)
                .setRouteDirective(directive).setOutcome(outcome).setSortNo(10);
    }

    private static String contentHash(List<PlatformFlowExecution> executionList,
                                      List<PlatformFlowEdge> edgeList) {
        return new FlowContentHashCalculator().calculate("browser", null, null,
                executionMaps(executionList), edgeMaps(edgeList));
    }

    private static List<Map<String, Object>> executionMaps(List<PlatformFlowExecution> executionList) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (PlatformFlowExecution execution : executionList) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("taskId", execution.getTaskId());
            value.put("requirement", execution.getRequirement());
            value.put("conditionEvaluatorId", execution.getConditionEvaluatorId());
            value.put("config", null);
            result.add(value);
        }
        return result;
    }

    private static List<Map<String, Object>> edgeMaps(List<PlatformFlowEdge> edgeList) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (PlatformFlowEdge edge : edgeList) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("sourceFlowNodeKey", edge.getSourceFlowNodeKey());
            value.put("targetFlowNodeKey", edge.getTargetFlowNodeKey());
            value.put("routeDirective", edge.getRouteDirective());
            value.put("outcome", edge.getOutcome());
            value.put("label", edge.getLabel());
            value.put("sortNo", edge.getSortNo());
            result.add(value);
        }
        return result;
    }
}
