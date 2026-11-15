package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow;

import com.github.sparkzxl.iam.flow.ExecutionRequirement;
import com.github.sparkzxl.iam.flow.FlowDefinition;
import com.github.sparkzxl.iam.flow.FlowExecution;
import com.github.sparkzxl.iam.flow.FlowReference;
import com.github.sparkzxl.iam.flow.FlowSource;
import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.iam.flow.binding.FlowResolutionResult;
import com.github.sparkzxl.iam.flow.binding.VersionedFlowLoader;
import com.github.sparkzxl.iam.flow.graph.FlowEdge;
import com.github.sparkzxl.iam.flow.graph.FlowOutcome;
import com.github.sparkzxl.iam.flow.source.FlowDefaultsProviderFactory;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.ClientFlowBindingQuery;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowMetricsRecorder;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowResolutionAuditRecorder;
import com.github.sparkzxl.oauth.administration.shared.contract.flow.TenantFlowSelectionQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * V2 Flow 选择解析器测试。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-08 15:20:00
 */
@ExtendWith(MockitoExtension.class)
class V2FlowSelectionResolverTest {

    @Mock
    private VersionedFlowLoader catalog;
    @Mock
    private TenantFlowSelectionQuery selectionQuery;
    @Mock
    private ClientFlowBindingQuery bindingQuery;
    @Mock
    private FlowResolutionAuditRecorder auditRecorder;
    @Mock
    private FlowMetricsRecorder metricsRecorder;

    @org.junit.jupiter.api.BeforeEach
    void setTenantContext() {
        com.github.sparkzxl.core.context.RequestLocalContextHolder.setTenantId("tenant-a");
    }

    @org.junit.jupiter.api.AfterEach
    void clearTenantContext() {
        com.github.sparkzxl.core.context.RequestLocalContextHolder.remove();
    }

    @Test
    void recordsBuiltinSourceWhenPlatformDefaultIsNotFound() {
        FlowDefinition builtIn = builtInBrowserFlow();
        when(catalog.loadPlatformDefault(FlowType.BROWSER))
                .thenReturn(FlowResolutionResult.notFound(FlowSource.PLATFORM_DEFAULT, FlowType.BROWSER));
        V2FlowSelectionResolver resolver = new V2FlowSelectionResolver(catalog, selectionQuery, bindingQuery,
                new FlowDefaultsProviderFactory(Collections.singletonList(
                        flowType -> flowType == FlowType.BROWSER ? builtIn : null)),
                auditRecorder, metricsRecorder);

        FlowDefinition resolved = resolver.resolve(null, FlowType.BROWSER);

        assertSame(builtIn, resolved);
        InOrder auditOrder = inOrder(auditRecorder);
        auditOrder.verify(auditRecorder).record(anyString(), isNull(), eq("browser"),
                eq(FlowSource.PLATFORM_DEFAULT.value()), eq("browser"), isNull(), eq("NOT_FOUND"),
                eq("fallback to built-in baseline"), isNull());
        auditOrder.verify(auditRecorder).record(anyString(), isNull(), eq("browser"),
                eq(FlowSource.BUILT_IN.value()), eq("browser-built-in"), isNull(), eq("RESOLVED"),
                eq("platform default NOT_FOUND fallback"), isNull());
        verify(metricsRecorder).recordResolution(FlowSource.BUILT_IN.value(), "browser", "RESOLVED");
    }

    @Test
    void recordsInvalidResultWithStableSourceValue() {
        when(catalog.loadPlatformDefault(FlowType.BROWSER)).thenReturn(
                FlowResolutionResult.invalid(FlowSource.PLATFORM_DEFAULT, "browser-default", 3,
                        Collections.singletonList("缺少结果边")));
        V2FlowSelectionResolver resolver = new V2FlowSelectionResolver(catalog, selectionQuery, bindingQuery,
                (FlowDefaultsProviderFactory) null, auditRecorder, metricsRecorder);

        resolver.resolve(null, FlowType.BROWSER);

        verify(auditRecorder).record(anyString(), isNull(), eq("browser"),
                eq(FlowSource.PLATFORM_DEFAULT.value()), eq("browser-default"), eq(3), eq("INVALID"),
                eq("platform default fail-closed"), isNull());
        verify(metricsRecorder).recordResolution(FlowSource.PLATFORM_DEFAULT.value(), "browser", "INVALID");
    }

    @Test
    void resolveWithResultDoesNotSwallowDisabledFailure() {
        FlowResolutionResult disabled = FlowResolutionResult.disabled(
                FlowSource.PLATFORM_DEFAULT, "browser-default", 3);
        when(catalog.loadPlatformDefault(FlowType.BROWSER)).thenReturn(disabled);
        V2FlowSelectionResolver resolver = new V2FlowSelectionResolver(catalog, selectionQuery, bindingQuery,
                (FlowDefaultsProviderFactory) null, auditRecorder, metricsRecorder);

        FlowResolutionResult result = resolver.resolveWithResult(null, FlowType.BROWSER);

        assertEquals(FlowResolutionResult.CODE_DISABLED, result.errorCode());
    }

    @Test
    void resolveWithResultDoesNotSwallowUnavailableFailure() {
        FlowResolutionResult unavailable = FlowResolutionResult.unavailable(
                FlowSource.PLATFORM_DEFAULT, "browser", "database unavailable");
        when(catalog.loadPlatformDefault(FlowType.BROWSER)).thenReturn(unavailable);
        V2FlowSelectionResolver resolver = new V2FlowSelectionResolver(catalog, selectionQuery, bindingQuery,
                (FlowDefaultsProviderFactory) null, auditRecorder, metricsRecorder);

        FlowResolutionResult result = resolver.resolveWithResult(null, FlowType.BROWSER);

        assertEquals(FlowResolutionResult.CODE_UNAVAILABLE, result.errorCode());
    }

    @Test
    void versionResumePreservesHashMismatchFailure() {
        FlowReference reference = new FlowReference(FlowSource.PLATFORM_DEFAULT, "browser-default", 3, "pinned");
        FlowResolutionResult mismatch = FlowResolutionResult.definitionHashMismatch(
                FlowSource.PLATFORM_DEFAULT, "browser-default", 3);
        when(catalog.loadByVersion(FlowSource.PLATFORM_DEFAULT, "browser-default", 3)).thenReturn(mismatch);
        V2FlowSelectionResolver resolver = new V2FlowSelectionResolver(catalog, selectionQuery, bindingQuery,
                (FlowDefaultsProviderFactory) null, auditRecorder, metricsRecorder);

        FlowResolutionResult result = resolver.resolveByVersionWithResult("client-a", reference);

        assertEquals(FlowResolutionResult.CODE_DEFINITION_HASH_MISMATCH, result.errorCode());
    }

    @Test
    void versionResumeRejectsResolvedDefinitionWhoseHashDiffersFromSessionReference() {
        FlowDefinition definition = builtInBrowserFlow();
        FlowReference reference = new FlowReference(FlowSource.PLATFORM_DEFAULT, definition.flowKey(), 3,
                "session-hash");
        FlowResolutionResult resolved = FlowResolutionResult.resolved(FlowSource.PLATFORM_DEFAULT,
                definition.flowKey(), 3, "stored-hash", definition);
        when(catalog.loadByVersion(FlowSource.PLATFORM_DEFAULT, definition.flowKey(), 3)).thenReturn(resolved);
        V2FlowSelectionResolver resolver = new V2FlowSelectionResolver(catalog, selectionQuery, bindingQuery,
                (FlowDefaultsProviderFactory) null, auditRecorder, metricsRecorder);

        FlowResolutionResult result = resolver.resolveByVersionWithResult("client-a", reference);

        assertEquals(FlowResolutionResult.CODE_DEFINITION_HASH_MISMATCH, result.errorCode());
    }

    @Test
    void clientCustomMissingDoesNotFallBackToTenantOrPlatform() {
        when(bindingQuery.findClientBinding("client-a", "browser")).thenReturn(
                new com.github.sparkzxl.oauth.administration.shared.contract.flow.FlowSelectionSnapshot("CUSTOM", "custom-a"));
        when(catalog.loadTenantCustom(org.mockito.ArgumentMatchers.anyString(), eq("custom-a")))
                .thenReturn(FlowResolutionResult.notFound(FlowSource.TENANT_CUSTOM, FlowType.BROWSER));
        V2FlowSelectionResolver resolver = new V2FlowSelectionResolver(catalog, selectionQuery, bindingQuery,
                (FlowDefaultsProviderFactory) null, null, null);
        FlowResolutionResult result = resolver.resolveWithResult("client-a", FlowType.BROWSER);
        org.assertj.core.api.Assertions.assertThat(result).isInstanceOf(FlowResolutionResult.NotFound.class);
        org.mockito.Mockito.verifyNoInteractions(selectionQuery);
        org.mockito.Mockito.verify(catalog, org.mockito.Mockito.never()).loadPlatformDefault(FlowType.BROWSER);
    }

    @Test
    void selectionSourceFailureCannotFallBackToBuiltIn() {
        when(bindingQuery.findClientBinding("client-a", "browser"))
                .thenThrow(new IllegalStateException("source unavailable"));
        V2FlowSelectionResolver resolver = new V2FlowSelectionResolver(catalog, selectionQuery, bindingQuery,
                new FlowDefaultsProviderFactory(Collections.singletonList(type -> builtInBrowserFlow())), null, null);
        assertEquals(FlowResolutionResult.CODE_UNAVAILABLE,
                resolver.resolveWithResult("client-a", FlowType.BROWSER).errorCode());
        org.mockito.Mockito.verifyNoInteractions(catalog, selectionQuery);
    }

    @Test
    void tenantCustomDisabledDoesNotFallBackToPlatform() {
        when(selectionQuery.findTenantSelection("tenant-a", "browser")).thenReturn(
                new com.github.sparkzxl.oauth.administration.shared.contract.flow.FlowSelectionSnapshot("CUSTOM", "tenant-flow"));
        when(catalog.loadTenantCustom("tenant-a", "tenant-flow")).thenReturn(
                FlowResolutionResult.disabled(FlowSource.TENANT_CUSTOM, "tenant-flow", 3));
        V2FlowSelectionResolver resolver = new V2FlowSelectionResolver(catalog, selectionQuery, bindingQuery,
                (FlowDefaultsProviderFactory) null, null, null);
        assertEquals(FlowResolutionResult.CODE_DISABLED, resolver.resolveWithResult(null, FlowType.BROWSER).errorCode());
        org.mockito.Mockito.verify(catalog, org.mockito.Mockito.never()).loadPlatformDefault(FlowType.BROWSER);
    }

    private static FlowDefinition builtInBrowserFlow() {
        FlowExecution execution = new FlowExecution("identity", "identity", ExecutionRequirement.REQUIRED,
                10, null, null);
        FlowEdge edge = new FlowEdge("identity-success", "identity", FlowOutcome.SUCCESS, null, false);
        return new FlowDefinition("browser-built-in", FlowType.BROWSER, null, "Built-in browser", true,
                Collections.singletonList(execution), Collections.singletonList(edge));
    }
}
