package com.github.sparkzxl.oauth.administration.authentication.interfaces;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.web.annotation.ResponseResult;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowAdministrationService;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import com.github.sparkzxl.oauth.bootstrap.support.advice.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 租户流程管理Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
class TenantFlowAdministrationControllerTest {

    private TenantFlowAdministrationService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(TenantFlowAdministrationService.class);
        TenantFlowAdministrationController controller = new TenantFlowAdministrationController(service,
                new RequestContextCurrentTenantProvider());
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class, GlobalExceptionHandler.class)
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                TenantFlowAdministrationController.class.getAnnotation(ResponseResult.class));
                        return true;
                    }
                })
                .build();
    }

    @Test
    void exposesResolvedGraphAtDedicatedRoute() throws Exception {
        when(service.getResolvedGraph("tenant-a", "browser")).thenReturn(new FlowGraphVO());

        mockMvc.perform(get("/admin/tenant/auth-flows/browser/resolved-graph").param("tenantId", "tenant-a").param("graphContract", "2"))
                .andExpect(status().isOk());

        verify(service).getResolvedGraph("tenant-a", "browser");
    }

    @Test
    void exposesTenantDraftListAtDedicatedRoute() throws Exception {
        when(service.getDrafts("tenant-a")).thenReturn(java.util.Collections.emptyList());
        RequestLocalContextHolder.setTenantId("tenant-a");
        try {
            mockMvc.perform(get("/admin/tenant/auth-flows/drafts"))
                    .andExpect(status().isOk());

            verify(service).getDrafts("tenant-a");
        } finally {
            RequestLocalContextHolder.setTenantId(null);
        }
    }

    @Test
    void exposesTenantDraftGraphAtDedicatedRoute() throws Exception {
        when(service.getDraftGraph(42L)).thenReturn(new FlowGraphVO());

        mockMvc.perform(get("/admin/tenant/auth-flows/drafts/42/graph").param("graphContract", "2"))
                .andExpect(status().isOk());

        verify(service).getDraftGraph(42L);
    }

    @Test
    void rejectsLegacyResolvedGraphContractBeforeServiceCall() throws Exception {
        mockMvc.perform(get("/admin/tenant/auth-flows/browser/resolved-graph").param("tenantId", "tenant-a"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("FLOW_GRAPH_CONTRACT_UPGRADE_REQUIRED"));
    }

    @Test
    void exposesAtomicTenantDraftGraphSaveRoute() throws Exception {
        when(service.updateDraftGraph(org.mockito.ArgumentMatchers.eq(42L), org.mockito.ArgumentMatchers.any()))
                .thenReturn(true);

        mockMvc.perform(put("/admin/tenant/auth-flows/drafts/42/graph")
                        .contentType("application/json")
                        .content("{\"lockVersion\":3,\"executions\":[],\"edges\":[]}"))
                .andExpect(status().isOk());

        verify(service).updateDraftGraph(org.mockito.ArgumentMatchers.eq(42L), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsLegacyPartialTenantDraftSaveRoutes() throws Exception {
        mockMvc.perform(put("/admin/tenant/auth-flows/drafts/42")
                        .contentType("application/json")
                        .content("{\"displayName\":\"partial\",\"lockVersion\":3}"))
                .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(put("/admin/tenant/auth-flows/drafts/42/executions")
                        .contentType("application/json")
                        .content("{\"executions\":[],\"lockVersion\":3}"))
                .andExpect(status().isNotFound());
    }
}
