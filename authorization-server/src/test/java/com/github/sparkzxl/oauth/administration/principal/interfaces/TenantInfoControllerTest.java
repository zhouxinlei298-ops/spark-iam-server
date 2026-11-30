package com.github.sparkzxl.oauth.administration.principal.interfaces;

import java.util.Arrays;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantAdminBootstrapDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapApplicationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapDefaultVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPreviewVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.service.TenantBootstrapPlanService;
import com.github.sparkzxl.oauth.administration.principal.application.service.TenantInfoService;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.administration.platform.application.service.TenantOssBootstrapProvisioner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 租户信息Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class TenantInfoControllerTest {

    @Mock
    private TenantInfoService tenantInfoService;
    @Mock
    private TenantOssBootstrapProvisioner tenantOssBootstrapProvisioner;
    @Mock
    private TenantBootstrapPlanService tenantBootstrapPlanService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new TenantInfoController(
                        new com.github.sparkzxl.oauth.administration.principal.application.service.TenantBootstrapTemplateManageService(
                                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantBootstrapTemplateRepository.class),
                                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.application.service.TenantBootstrapPlanLoader.class)),
                        tenantInfoService, tenantOssBootstrapProvisioner,
                        tenantBootstrapPlanService, noOpGuard())).build();
    }

    @Test
    void oldSaveContractIsRemovedAndBootstrapDelegatesToAggregateCreation() throws Exception {
        TenantInfoSaveDTO request = new TenantInfoSaveDTO()
                .setTenantId("tenant-a")
                .setName("Tenant A")
                .setStatus(Boolean.TRUE)
                .setAdmin(new TenantAdminBootstrapDTO().setUsername("tenant-admin").setPassword("Bootstrap!234A"))
                .setApplications(Arrays.asList(
                        new TenantBootstrapApplicationDTO().setAppType("pc").setAppName("Tenant A PC")
                                .setAppUrl("https://tenant-a.example.com")
                                .setRedirectUri("https://tenant-a.example.com/login/callback")
                                .setLogoutRedirectUri("https://tenant-a.example.com/signed-out"),
                        new TenantBootstrapApplicationDTO().setAppType("wap").setAppName("Tenant A WAP")
                                .setAppUrl("https://tenant-a.example.com/h5")
                                .setRedirectUri("https://tenant-a.example.com/h5/login/callback")
                                .setLogoutRedirectUri("https://tenant-a.example.com/h5/signed-out")));
        request.setRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11");
        when(tenantInfoService.bootstrap(request)).thenReturn(true);

        mockMvc.perform(post("/admin/tenant/save").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());

        String payload = "{\"tenantId\":\"tenant-a\",\"name\":\"Tenant A\",\"status\":true,"
                + "\"admin\":{\"username\":\"tenant-admin\",\"password\":\"Bootstrap!234A\"},"
                + "\"applications\":["
                + "{\"appType\":\"pc\",\"appName\":\"Tenant A PC\",\"appUrl\":\"https://tenant-a.example.com\","
                + "\"redirectUri\":\"https://tenant-a.example.com/login/callback\","
                + "\"logoutRedirectUri\":\"https://tenant-a.example.com/signed-out\"},"
                + "{\"appType\":\"wap\",\"appName\":\"Tenant A WAP\",\"appUrl\":\"https://tenant-a.example.com/h5\","
                + "\"redirectUri\":\"https://tenant-a.example.com/h5/login/callback\","
                + "\"logoutRedirectUri\":\"https://tenant-a.example.com/h5/signed-out\"}]}";
        mockMvc.perform(post("/admin/tenant/bootstrap").contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11")
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(true));
        verify(tenantInfoService).bootstrap(request);
    }

    @Test
    void bootstrapDefaultAndPreviewUsePlanService() throws Exception {
        when(tenantBootstrapPlanService.defaultPlan()).thenReturn(TenantBootstrapDefaultVO.builder().build());
        when(tenantBootstrapPlanService.preview(new TenantInfoSaveDTO()))
                .thenReturn(TenantBootstrapPreviewVO.builder().build());

        mockMvc.perform(get("/admin/tenant/bootstrap/default"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/admin/tenant/bootstrap/preview").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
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
