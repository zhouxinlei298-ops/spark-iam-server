package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowAdministrationService;
import com.github.sparkzxl.oauth.administration.platform.application.blueprint.BrowserFlowBlueprintContributor;
import com.github.sparkzxl.oauth.administration.platform.application.blueprint.DirectGrantFlowBlueprintContributor;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO;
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
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentSubjectProvider;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程图查询服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
class FlowGraphQueryServiceTest {

    @Test
    void projectsExplicitGroupsWithMemberOrderAndNodeGroupKey() {
        Fixtures fixtures = new Fixtures();
        when(fixtures.platformDefinitions.getOne(any()))
                .thenReturn(platformDefinition(8L, "browser-default", 8, "PUBLISHED"));
        when(fixtures.platformExecutions.list(any())).thenReturn(Arrays.asList(
                platformExecution(10L, "verification-otp", 10),
                platformExecution(11L, "verification-sms", 20)));
        when(fixtures.platformEdges.list(any())).thenReturn(Collections.emptyList());
        when(fixtures.platformGroups.list(any())).thenReturn(Collections.singletonList(
                new com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowGroup()
                        .setFlowDefinitionId(8L)
                        .setGroupKey("second-factor")
                        .setGroupType("GROUP")
                        .setRequirement("ALTERNATIVE")
                        .setMemberFlowNodeKeys("verification-otp,verification-sms")
                        .setSortNo(0)));

        FlowGraphVO graph = fixtures.service.platformVersionGraph("browser-default", 8);

        assertEquals(1, graph.getGroups().size());
        assertEquals("second-factor", graph.getGroups().get(0).getGroupKey());
        assertEquals("GROUP", graph.getGroups().get(0).getType());
        assertEquals("ALTERNATIVE", graph.getGroups().get(0).getRequirement());
        assertEquals(Arrays.asList("verification-otp", "verification-sms"),
                graph.getGroups().get(0).getMemberFlowNodeKeys());
        assertEquals(2, graph.getNodes().stream()
                .filter(node -> "second-factor".equals(node.getGroupKey())).count());
    }

    @Test
    void mapsSelectedPlatformVersionWithoutTaskConfig() {
        Fixtures fixtures = new Fixtures();
        when(fixtures.platformDefinitions.getOne(any())).thenReturn(platformDefinition(8L, "browser-default", 8, "PUBLISHED"));
        when(fixtures.platformExecutions.list(any())).thenReturn(Arrays.asList(
                platformExecution(10L, "password-form", 10), platformExecution(11L, "mfa-form", 20)));
        when(fixtures.platformEdges.list(any())).thenReturn(Collections.singletonList(
                platformEdge(20L, "password-form", "mfa-form", "SUCCESS")));

        FlowGraphVO graph = fixtures.service.platformVersionGraph("browser-default", 8);

        assertEquals("PLATFORM_VERSION", graph.getSource());
        assertTrue(graph.getNodes().stream().anyMatch(n -> "password-form".equals(n.getTaskId())));
        assertFalse(graph.toString().contains("secret-config"));
        assertTrue(graph.getEdges().stream().anyMatch(e -> "edge:20".equals(e.getId())));
    }

    @Test
    void mapsDirectGrantPasswordAndMfaTasksToAuthenticationServer() {
        Fixtures fixtures = new Fixtures();
        PlatformFlowDefinition definition = platformDefinition(102L, "direct-grant-default", 1, "PUBLISHED");
        definition.setFlowType("direct-grant");
        when(fixtures.platformDefinitions.getOne(any())).thenReturn(definition);
        when(fixtures.platformExecutions.list(any())).thenReturn(Arrays.asList(
                platformExecution(1004L, "password", 10), platformExecution(1005L, "verification", 20)));
        when(fixtures.platformEdges.list(any())).thenReturn(Collections.emptyList());

        FlowGraphVO graph = fixtures.service.platformVersionGraph("direct-grant-default", 1);

        assertTrue(graph.getNodes().stream().anyMatch(n -> "password".equals(n.getTaskId())
                && "AUTH_SERVER".equals(n.getActorId())));
        assertTrue(graph.getNodes().stream().anyMatch(n -> "verification".equals(n.getTaskId())
                && "AUTH_SERVER".equals(n.getActorId())));
    }

    @Test
    void resolvesCustomAndInheritedTenantGraphUsingSelection() {
        Fixtures fixtures = new Fixtures();
        when(fixtures.tenantSelections.getOne(any())).thenReturn(new TenantFlowSelection()
                .setSelectionMode("CUSTOM").setCustomFlowKey("tenant-browser"));
        when(fixtures.tenantDefinitions.getOne(any())).thenReturn(tenantDefinition(18L, "tenant-browser", "BROWSER", 3, "PUBLISHED"));
        when(fixtures.tenantExecutions.list(any())).thenReturn(Collections.emptyList());
        when(fixtures.tenantEdges.list(any())).thenReturn(Collections.emptyList());

        assertEquals("TENANT_CUSTOM", fixtures.service.resolvedTenantGraph("tenant-a", "BROWSER").getSource());

        when(fixtures.tenantSelections.getOne(any())).thenReturn(null);
        when(fixtures.platformDefinitions.getOne(any())).thenReturn(platformDefinition(8L, "browser-default", 8, "PUBLISHED"));
        when(fixtures.platformExecutions.list(any())).thenReturn(Collections.emptyList());
        when(fixtures.platformEdges.list(any())).thenReturn(Collections.emptyList());
        assertEquals("PLATFORM_INHERITED", fixtures.service.resolvedTenantGraph("tenant-b", "BROWSER").getSource());
    }

    @Test
    void marksDraftGraphsWithTheirDraftSource() {
        Fixtures fixtures = new Fixtures();
        when(fixtures.platformDefinitions.getById(8L)).thenReturn(platformDefinition(8L, "browser-default", 8, "DRAFT"));
        when(fixtures.platformExecutions.list(any())).thenReturn(Collections.emptyList());
        when(fixtures.platformEdges.list(any())).thenReturn(Collections.emptyList());

        assertEquals("PLATFORM_DRAFT", fixtures.service.platformDraftGraph(8L).getSource());
    }

    @Test
    void rejectsTenantMismatchBeforeAnyRepositoryQuery() {
        Fixtures fixtures = new Fixtures();

        RequestLocalContextHolder.setTenantId("tenant-b");
        try {
            assertThrows(IllegalArgumentException.class,
                    () -> fixtures.tenantAdministrationService().getResolvedGraph("tenant-a", "BROWSER"));
        } finally {
            RequestLocalContextHolder.remove();
        }

        verify(fixtures.tenantSelections, never()).getOne(any());
    }

    @Test
    void mapsTargetlessTerminateEdgeToSyntheticTerminalInsteadOfTask() {
        Fixtures fixtures = new Fixtures();
        when(fixtures.platformDefinitions.getOne(any())).thenReturn(platformDefinition(8L, "browser-default", 8, "PUBLISHED"));
        when(fixtures.platformExecutions.list(any())).thenReturn(Collections.singletonList(platformExecution(10L, "password-form", 10)));
        when(fixtures.platformEdges.list(any())).thenReturn(Collections.singletonList(
                platformEdge(25L, "password-form", null, "ERROR")));

        FlowGraphVO graph = fixtures.service.platformVersionGraph("browser-default", 8);

        assertEquals("result:25", graph.getEdges().stream()
                .filter(e -> "edge:25".equals(e.getId())).findFirst().get().getTargetId());
        assertTrue(graph.getNodes().stream().anyMatch(n -> "result:25".equals(n.getId())
                && "TERMINAL".equals(n.getKind())));
    }

    @Test
    void mapsTargetlessShowPageEdgeToSyntheticBrowserPage() {
        Fixtures fixtures = new Fixtures();
        when(fixtures.platformDefinitions.getOne(any())).thenReturn(platformDefinition(8L, "browser-default", 8, "PUBLISHED"));
        when(fixtures.platformExecutions.list(any())).thenReturn(Collections.singletonList(platformExecution(10L, "password-form", 10)));
        PlatformFlowEdge showPage = platformEdge(26L, "password-form", null, "REJECTED");
        showPage.setLabel("密码错误页");
        when(fixtures.platformEdges.list(any())).thenReturn(Collections.singletonList(showPage));

        FlowGraphVO graph = fixtures.service.platformVersionGraph("browser-default", 8);

        assertEquals("result:26", graph.getEdges().stream()
                .filter(e -> "edge:26".equals(e.getId())).findFirst().get().getTargetId());
        assertTrue(graph.getNodes().stream().anyMatch(n -> "result:26".equals(n.getId())
                && "TERMINAL".equals(n.getKind())));
    }

    @Test
    void keepsHistoricalSuccessPathWithEmptyDiagnostics() {
        Fixtures fixtures = new Fixtures();
        when(fixtures.platformDefinitions.getOne(any())).thenReturn(platformDefinition(101L, "browser-default", 1, "PUBLISHED"));
        when(fixtures.platformExecutions.list(any())).thenReturn(Arrays.asList(
                platformExecution(1001L, "identity-verification", 10), platformExecution(1002L, "verification", 20)));
        when(fixtures.platformEdges.list(any())).thenReturn(Collections.singletonList(
                platformEdge(1L, "identity-verification", "verification", "SUCCESS")));

        FlowGraphVO graph = fixtures.service.platformVersionGraph("browser-default", 1);

        assertTrue(graph.getDiagnostics().isEmpty());
        assertTrue(graph.getValid());
        assertTrue(graph.getNodes().stream().anyMatch(e -> "execution:verification".equals(e.getId())));
        assertTrue(graph.getEdges().stream().anyMatch(e -> "edge:1".equals(e.getId())));
    }

    private static PlatformFlowDefinition platformDefinition(Long id, String key, int version, String status) {
        return new PlatformFlowDefinition().setId(id).setFlowKey(key).setFlowType("browser")
                .setVersion(version).setStatus(status).setEnabled(true);
    }

    private static TenantFlowDefinition tenantDefinition(Long id, String key, String type, int version, String status) {
        return new TenantFlowDefinition().setId(id).setTenantId("tenant-a").setFlowKey(key).setFlowType(type)
                .setVersion(version).setStatus(status).setEnabled(true);
    }

    private static PlatformFlowExecution platformExecution(Long id, String taskId, int ignoredLegacyOrder) {
        return new PlatformFlowExecution().setId(id).setTaskId(taskId).setRequirement("REQUIRED")
                .setFlowNodeKey(taskId)
                .setConfig("secret-config");
    }

    private static PlatformFlowEdge platformEdge(Long id, String source, String target, String outcome) {
        return new PlatformFlowEdge().setId(id).setSourceFlowNodeKey(source).setTargetFlowNodeKey(target)
                .setOutcome(outcome);
    }

    /**
     * 测试夹具。
     *
     * @author zhouxinlei
     * @since 2026-08-04
     */
    private static final class Fixtures {
        private final PlatformFlowDefinitionRepository platformDefinitions = mock(PlatformFlowDefinitionRepository.class);
        private final PlatformFlowExecutionRepository platformExecutions = mock(PlatformFlowExecutionRepository.class);
        private final PlatformFlowEdgeRepository platformEdges = mock(PlatformFlowEdgeRepository.class);
        private final TenantFlowDefinitionRepository tenantDefinitions = mock(TenantFlowDefinitionRepository.class);
        private final TenantFlowExecutionRepository tenantExecutions = mock(TenantFlowExecutionRepository.class);
        private final TenantFlowEdgeRepository tenantEdges = mock(TenantFlowEdgeRepository.class);
        private final TenantFlowSelectionRepository tenantSelections = mock(TenantFlowSelectionRepository.class);
        private final PlatformFlowGroupRepository platformGroups =
                mock(PlatformFlowGroupRepository.class);
        private final TenantFlowGroupRepository tenantGroups = mock(TenantFlowGroupRepository.class);
        private final FlowGraphComposer composer = new FlowGraphComposer(
                new FlowTypeBlueprintRegistry(Arrays.asList(
                        new BrowserFlowBlueprintContributor(false),
                        new DirectGrantFlowBlueprintContributor())),
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()));
        private final FlowGraphQueryService service = new FlowGraphQueryService(platformDefinitions, platformExecutions,
                platformEdges, tenantDefinitions, tenantExecutions, tenantEdges, tenantSelections,
                platformGroups, tenantGroups,
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()),
                composer);

        private TenantFlowAdministrationService tenantAdministrationService() {
            return new TenantFlowAdministrationService(tenantDefinitions, tenantExecutions, tenantEdges,
                    mock(TenantFlowGroupRepository.class),
                    tenantSelections, platformDefinitions, platformExecutions, platformEdges,
                    mock(FlowContentHashCalculator.class), mock(FlowPublishValidator.class),
                    mock(FlowEventOutboxPublisher.class), mock(com.github.sparkzxl.oauth.iam.telemetry.application.service.FlowPublicationSecurityAuditPublisher.class), mock(FlowMetricsRecorder.class),
                    new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()), service,
                    mock(FlowTopologyCompilationService.class),
                    mock(FlowDraftImpactAnalyzer.class), new RequestContextCurrentTenantProvider(), new RequestContextCurrentSubjectProvider());
        }
    }
}
