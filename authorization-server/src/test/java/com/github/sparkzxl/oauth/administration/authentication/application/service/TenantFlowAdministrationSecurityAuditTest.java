package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.github.sparkzxl.iam.flow.task.FlowTaskRegistry;
import java.util.Collections;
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
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentSubjectProvider;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.FlowSecurityAuditContext;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.FlowPublicationSecurityAuditPublisher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 租户 Flow 恢复默认的可靠安全审计测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
class TenantFlowAdministrationSecurityAuditTest {

    @Test
    void recordsRestoreOnlyAfterPersistingAnActualCustomToDefaultTransition() {
        TenantFlowSelectionRepository selectionRepository = mock(TenantFlowSelectionRepository.class);
        TenantFlowDefinitionRepository definitionRepository = mock(TenantFlowDefinitionRepository.class);
        FlowPublicationSecurityAuditPublisher auditPublisher = mock(FlowPublicationSecurityAuditPublisher.class);
        TenantFlowSelection selection = customSelection();
        when(selectionRepository.getOne(any())).thenReturn(selection);
        // updateSelection 已改为显式 UpdateWrapper（含把 custom_flow_key 置 null），持久化出口是 update(any())。
        when(selectionRepository.update(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(true);
        when(definitionRepository.getOne(any())).thenReturn(previousPublished());

        TenantFlowAdministrationService service = service(definitionRepository, selectionRepository, auditPublisher);

        assertTrue(service.restoreDefault("untrusted-request-tenant", "untrusted-request-flow-type"));

        assertEquals("INHERIT_DEFAULT", selection.getSelectionMode());
        ArgumentCaptor<FlowSecurityAuditContext> contextCaptor = ArgumentCaptor.forClass(FlowSecurityAuditContext.class);
        verify(auditPublisher).restoreDefault(contextCaptor.capture());
        assertEquals("stored-tenant", contextCaptor.getValue().tenantId());
        assertEquals("browser", contextCaptor.getValue().flowType());
        assertEquals("stored-browser-custom", contextCaptor.getValue().flowKey());
    }

    @Test
    void doesNotRecordRestoreWhenSelectionAlreadyInheritsDefault() {
        TenantFlowSelectionRepository selectionRepository = mock(TenantFlowSelectionRepository.class);
        FlowPublicationSecurityAuditPublisher auditPublisher = mock(FlowPublicationSecurityAuditPublisher.class);
        when(selectionRepository.getOne(any())).thenReturn(new TenantFlowSelection()
                .setTenantId("stored-tenant").setFlowType("browser")
                .setSelectionMode("INHERIT_DEFAULT").setCustomFlowKey(null));

        TenantFlowAdministrationService service = service(mock(TenantFlowDefinitionRepository.class),
                selectionRepository, auditPublisher);

        assertTrue(service.restoreDefault("untrusted-request-tenant", "untrusted-request-flow-type"));

        verify(auditPublisher, never()).restoreDefault(any(FlowSecurityAuditContext.class));
    }

    @Test
    void doesNotRecordRestoreWhenSelectionPersistenceFails() {
        TenantFlowSelectionRepository selectionRepository = mock(TenantFlowSelectionRepository.class);
        TenantFlowDefinitionRepository definitionRepository = mock(TenantFlowDefinitionRepository.class);
        FlowPublicationSecurityAuditPublisher auditPublisher = mock(FlowPublicationSecurityAuditPublisher.class);
        TenantFlowSelection selection = customSelection();
        when(selectionRepository.getOne(any())).thenReturn(selection);
        when(selectionRepository.update(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(false);
        when(definitionRepository.getOne(any())).thenReturn(previousPublished());

        TenantFlowAdministrationService service = service(definitionRepository, selectionRepository, auditPublisher);

        assertFalse(service.restoreDefault("untrusted-request-tenant", "untrusted-request-flow-type"));

        verify(auditPublisher, never()).restoreDefault(any(FlowSecurityAuditContext.class));
    }

    private static TenantFlowAdministrationService service(TenantFlowDefinitionRepository definitions,
                                                           TenantFlowSelectionRepository selections,
                                                           FlowPublicationSecurityAuditPublisher auditPublisher) {
        return new TenantFlowAdministrationService(definitions, mock(TenantFlowExecutionRepository.class),
                mock(TenantFlowEdgeRepository.class),
                mock(com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowGroupRepository.class),
                selections, mock(PlatformFlowDefinitionRepository.class),
                mock(PlatformFlowExecutionRepository.class), mock(PlatformFlowEdgeRepository.class),
                mock(FlowContentHashCalculator.class), mock(FlowPublishValidator.class),
                mock(FlowEventOutboxPublisher.class), auditPublisher, mock(FlowMetricsRecorder.class),
                new FlowTaskRegistry(Collections.emptyList(), Collections.emptyList()),
                mock(FlowGraphQueryService.class), mock(FlowTopologyCompilationService.class),
                mock(FlowDraftImpactAnalyzer.class), new RequestContextCurrentTenantProvider(), new RequestContextCurrentSubjectProvider());
    }

    private static TenantFlowSelection customSelection() {
        return new TenantFlowSelection().setTenantId("stored-tenant").setFlowType("browser")
                .setSelectionMode("CUSTOM").setCustomFlowKey("stored-browser-custom").setLockVersion(0);
    }

    private static TenantFlowDefinition previousPublished() {
        return new TenantFlowDefinition().setTenantId("stored-tenant").setFlowType("browser")
                .setFlowKey("stored-browser-custom").setVersion(4).setContentHash("stored-content-hash")
                .setStatus("PUBLISHED");
    }
}
