package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowContentHashCalculator;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowPublishValidator;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowEventOutboxPublisher;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowMetricsRecorder;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowGraphQueryService;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowTopologyCompilationService;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowDraftImpactAnalyzer;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.PlatformFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowSelectionRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowEdge;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowEdge;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowExecution;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentSubjectProvider;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.FlowPublicationSecurityAuditPublisher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 租户流程管理租户Propagation测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
class TenantFlowAdministrationTenantPropagationTest {

    @Test
    void copiesTenantIdToExecutionsAndEdgesWhenCreatingDraft() {
        TenantFlowDefinitionRepository definitions = mock(TenantFlowDefinitionRepository.class);
        TenantFlowExecutionRepository executions = mock(TenantFlowExecutionRepository.class);
        TenantFlowEdgeRepository edges = mock(TenantFlowEdgeRepository.class);
        PlatformFlowDefinitionRepository platformDefinitions = mock(PlatformFlowDefinitionRepository.class);
        PlatformFlowExecutionRepository platformExecutions = mock(PlatformFlowExecutionRepository.class);
        PlatformFlowEdgeRepository platformEdges = mock(PlatformFlowEdgeRepository.class);

        when(definitions.getOne(any())).thenReturn(null);
        when(platformDefinitions.getOne(any())).thenReturn(new PlatformFlowDefinition()
                .setId(100L).setFlowType("browser").setFlowKey("browser-default")
                .setVersion(1).setStatus("PUBLISHED").setEnabled(true));
        when(definitions.list(any())).thenReturn(Collections.emptyList());
        when(definitions.save(any())).thenAnswer(invocation -> {
            TenantFlowDefinition definition = invocation.getArgument(0);
            definition.setId(500L);
            return true;
        });
        when(platformExecutions.list(any())).thenReturn(Collections.singletonList(new PlatformFlowExecution()
                .setId(1L).setFlowDefinitionId(100L).setTaskId("task")
                .setFlowNodeKey("node").setRequirement("REQUIRED")));
        when(platformEdges.list(any())).thenReturn(Collections.singletonList(new PlatformFlowEdge()
                .setId(2L).setFlowDefinitionId(100L).setSourceFlowNodeKey("node")
                .setTargetFlowNodeKey(null).setOutcome("SUCCESS")));

        service(definitions, executions, edges, platformDefinitions, platformExecutions, platformEdges)
                .customize("tenant-a", "browser");

        ArgumentCaptor<TenantFlowExecution> executionCaptor = ArgumentCaptor.forClass(TenantFlowExecution.class);
        verify(executions).save(executionCaptor.capture());
        assertEquals("tenant-a", executionCaptor.getValue().getTenantId());
        assertEquals(Long.valueOf(500L), executionCaptor.getValue().getFlowDefinitionId());

        ArgumentCaptor<TenantFlowEdge> edgeCaptor = ArgumentCaptor.forClass(TenantFlowEdge.class);
        verify(edges).save(edgeCaptor.capture());
        assertEquals("tenant-a", edgeCaptor.getValue().getTenantId());
        assertEquals(Long.valueOf(500L), edgeCaptor.getValue().getFlowDefinitionId());
    }

    private static TenantFlowAdministrationService service(
            TenantFlowDefinitionRepository definitions,
            TenantFlowExecutionRepository executions,
            TenantFlowEdgeRepository edges,
            PlatformFlowDefinitionRepository platformDefinitions,
            PlatformFlowExecutionRepository platformExecutions,
            PlatformFlowEdgeRepository platformEdges) {
        return new TenantFlowAdministrationService(definitions, executions, edges,
                mock(com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowGroupRepository.class),
                mock(TenantFlowSelectionRepository.class), platformDefinitions, platformExecutions, platformEdges,
                mock(FlowContentHashCalculator.class), mock(FlowPublishValidator.class),
                mock(FlowEventOutboxPublisher.class), mock(FlowPublicationSecurityAuditPublisher.class),
                mock(FlowMetricsRecorder.class), new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()),
                mock(FlowGraphQueryService.class), mock(FlowTopologyCompilationService.class),
                mock(FlowDraftImpactAnalyzer.class), new RequestContextCurrentTenantProvider(), new RequestContextCurrentSubjectProvider());
    }
}
