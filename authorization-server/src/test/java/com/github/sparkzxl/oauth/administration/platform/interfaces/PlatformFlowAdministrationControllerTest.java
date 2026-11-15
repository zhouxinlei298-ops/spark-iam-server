package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.web.annotation.ResponseResult;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import java.util.Collections;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowContentHashRecalculationResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphViewMode;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowListVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowVersionVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowContentHashRecalculationService;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowMetricsRecorder;
import com.github.sparkzxl.oauth.administration.platform.application.service.PlatformFlowAdministrationService;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.bootstrap.support.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 平台流程管理Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-08-03
 */
class PlatformFlowAdministrationControllerTest {

    private MockMvc mockMvc;
    private PlatformFlowAdministrationService service;
    private FlowContentHashRecalculationService recalculationService;

    @BeforeEach
    void setUp() {
        service = mock(PlatformFlowAdministrationService.class);
        recalculationService = mock(FlowContentHashRecalculationService.class);
        PlatformFlowAdministrationController controller = new PlatformFlowAdministrationController(
                service,
                mock(FlowMetricsRecorder.class),
                recalculationService, noOpGuard());
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class, GlobalExceptionHandler.class)
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                PlatformFlowAdministrationController.class.getAnnotation(ResponseResult.class));
                        return true;
                    }
                })
                .build();
    }

    @Test
    void deletesPlatformDraftThroughDedicatedEndpoint() throws Exception {
        mockMvc.perform(delete("/admin/platform/auth-flows/drafts/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void requiresFlowTypeWhenListingRegisteredTasks() throws Exception {
        mockMvc.perform(get("/admin/platform/auth-flows/tasks"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsPlatformFlowsWithDisplayText() throws Exception {
        PlatformFlowVersionVO version = new PlatformFlowVersionVO()
                .setStatus("PUBLISHED")
                .setStatusName("已发布");
        PlatformFlowListVO group = new PlatformFlowListVO()
                .setFlowType("browser")
                .setFlowTypeName("浏览器授权登录")
                .setPublished(version);
        when(service.listPlatformFlows()).thenReturn(Collections.singletonList(group));

        mockMvc.perform(get("/admin/platform/auth-flows/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0].flowType").value("browser"))
                .andExpect(jsonPath("$.result[0].flowTypeName").value("浏览器授权登录"))
                .andExpect(jsonPath("$.result[0].published.statusName").value("已发布"));

        verify(service).listPlatformFlows();
    }

    @Test
    void listsVersionHistoryWithDisplayText() throws Exception {
        PlatformFlowVersionVO version = new PlatformFlowVersionVO()
                .setStatus("RETIRED")
                .setStatusName("已退役");
        when(service.getVersionHistory("browser-default")).thenReturn(Collections.singletonList(version));

        mockMvc.perform(get("/admin/platform/auth-flows/browser-default/versions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0].status").value("RETIRED"))
                .andExpect(jsonPath("$.result[0].statusName").value("已退役"));

        verify(service).getVersionHistory("browser-default");
    }

    @Test
    void requiresFlowTypeWhenListingConditionEvaluators() throws Exception {
        mockMvc.perform(get("/admin/platform/auth-flows/condition-evaluators"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void recalculatesContentHashesAsDryRunByDefault() throws Exception {
        FlowContentHashRecalculationResult dryRun = new FlowContentHashRecalculationResult();
        dryRun.setApplied(false);
        dryRun.setMismatched(7);
        when(recalculationService.recalculate(false, null, null)).thenReturn(dryRun);

        mockMvc.perform(post("/admin/platform/auth-flows/content-hashes:recalculate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.applied").value(false))
                .andExpect(jsonPath("$.result.mismatched").value(7));

        verify(recalculationService).recalculate(false, null, null);
    }

    @Test
    void recalculatesContentHashesOnlyWhenApplyIsExplicitlyRequested() throws Exception {
        FlowContentHashRecalculationResult applied = new FlowContentHashRecalculationResult();
        applied.setApplied(true);
        applied.setUpdated(3);
        when(recalculationService.recalculate(true, "tenant-a", "browser-default")).thenReturn(applied);

        mockMvc.perform(post("/admin/platform/auth-flows/content-hashes:recalculate")
                        .param("apply", "true")
                        .param("tenantId", "tenant-a")
                        .param("flowKey", "browser-default"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.applied").value(true))
                .andExpect(jsonPath("$.result.updated").value(3));

        verify(recalculationService).recalculate(true, "tenant-a", "browser-default");
    }

    @Test
    void exposesDedicatedVersionGraphRoute() throws Exception {
        when(service.getVersionGraph("browser-default", 8, FlowGraphViewMode.SIMPLIFIED))
                .thenReturn(new FlowGraphVO());

        mockMvc.perform(get("/admin/platform/auth-flows/browser-default/versions/8/graph").param("graphContract", "2"))
                .andExpect(status().isOk());

        verify(service).getVersionGraph("browser-default", 8, FlowGraphViewMode.SIMPLIFIED);
    }

    @Test
    void rejectsLegacyVersionGraphContractBeforeServiceCall() throws Exception {
        mockMvc.perform(get("/admin/platform/auth-flows/browser-default/versions/8/graph"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("FLOW_GRAPH_CONTRACT_UPGRADE_REQUIRED"));
    }

    @Test
    void exposesDedicatedDraftGraphRoute() throws Exception {
        when(service.getDraftGraph(42L, FlowGraphViewMode.RUNTIME)).thenReturn(new FlowGraphVO());

        mockMvc.perform(get("/admin/platform/auth-flows/drafts/42/graph")
                        .param("graphContract", "2")
                        .param("view", "runtime"))
                .andExpect(status().isOk());

        verify(service).getDraftGraph(42L, FlowGraphViewMode.RUNTIME);
    }

    @Test
    void exposesAtomicDraftGraphSaveRoute() throws Exception {
        when(service.updateDraftGraph(org.mockito.ArgumentMatchers.eq(42L), org.mockito.ArgumentMatchers.any()))
                .thenReturn(true);

        mockMvc.perform(put("/admin/platform/auth-flows/drafts/42/graph")
                        .contentType("application/json")
                        .content("{\"lockVersion\":3,\"executions\":[],\"edges\":[]}"))
                .andExpect(status().isOk());

        verify(service).updateDraftGraph(org.mockito.ArgumentMatchers.eq(42L), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsLegacyPartialDraftSaveRoutes() throws Exception {
        mockMvc.perform(put("/admin/platform/auth-flows/drafts/42")
                        .contentType("application/json")
                        .content("{\"displayName\":\"partial\",\"lockVersion\":3}"))
                .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(put("/admin/platform/auth-flows/drafts/42/executions")
                        .contentType("application/json")
                        .content("{\"executions\":[],\"lockVersion\":3}"))
                .andExpect(status().isNotFound());
    }
    private static SensitiveOperationGuardPort noOpGuard() {
        return new SensitiveOperationGuardPort() {
            @Override
            public com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket
                    requireExecutionPermission(String operationType, String operationReference,
                                               java.util.Map<String, String> params) {
                return new com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket(
                        operationType, operationReference, "tenant", "subject", "client", "v1");
            }

            @Override
            public void reportExecution(
                    com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket ticket,
                    boolean succeeded) {
            }
        };
    }
}
