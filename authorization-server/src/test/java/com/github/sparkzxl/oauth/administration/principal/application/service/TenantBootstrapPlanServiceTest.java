package com.github.sparkzxl.oauth.administration.principal.application.service;

import java.util.Arrays;
import java.util.Collections;

import com.github.sparkzxl.oauth.administration.principal.application.model.TenantAdminBootstrapDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapApplicationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapDefaultVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantBootstrapTemplateRepository;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO;
import com.github.sparkzxl.oauth.administration.shared.domain.service.RequestKeyDeriver;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 租户引导计划服务测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class TenantBootstrapPlanServiceTest {

    private static final String PASSWORD = "Bootstrap!234A";
    private final TenantBootstrapPlanService service = new TenantBootstrapPlanService(new TenantBootstrapPlanLoader(
            new TenantBootstrapTemplateCache(), nullRepo()),
            new com.github.sparkzxl.oauth.administration.shared.contract.application.ApolloClientSpecification());

    private TenantBootstrapTemplateRepository nullRepo() {
        TenantBootstrapTemplateRepository repository = org.mockito.Mockito.mock(TenantBootstrapTemplateRepository.class);
        org.mockito.Mockito.when(repository.findActiveByCode(org.mockito.ArgumentMatchers.anyString())).thenReturn(null);
        return repository;
    }

    @Test
    void defaultPlanHasNoSecretOrEnvironmentUrl() {
        TenantBootstrapDefaultVO result = service.defaultPlan();

        assertThat(result.getAdminUsername()).isEqualTo("admin");
        assertThat(result.getApplications()).hasSize(1)
                .extracting("appType").containsExactly("pc");
        assertThat(result.getApplications()).extracting("appUrl").containsOnly("");
        assertThat(result.getTemplates()).extracting("templateCode")
                .containsExactlyInAnyOrder("organization", "user", "role", "menu", "station");
        assertThat(result.getRoleGroupCount()).isEqualTo(1);
        assertThat(result.getOrganizationGroupCount()).isEqualTo(1);
        assertThat(result.getStationGroupCount()).isEqualTo(1);
        assertThat(String.valueOf(result)).doesNotContain(PASSWORD);
    }

    @Test
    void prepareAppliesAdminAndApplicationsWithoutExposingPassword() {
        TenantBootstrapPlan result = service.prepare(request());

        assertThat(result.getAdmin().getUsername()).isEqualTo("tenant-admin");
        assertThat(result.getAdmin().getPassword()).isEqualTo(PASSWORD);
        assertThat(result.getAdmin().getPhoneNumber()).isNotBlank();
        assertThat(result.getApplications()).hasSize(1);
        assertThat(result.getApplications()).extracting("appType").containsOnly("pc");
        assertThat(result.getApplications()).extracting("bootstrapGroup").containsExactly("pc");
        assertThat(result.getApplications()).extracting("redirectUri").doesNotContain("https://tenant-a.example.com");
        // preview 的 describe 取请求应用名（工作台），契约 describe（认证授权PC应用）仅在未覆盖时保留
        assertThat(service.preview(request()).getApplications()).extracting("describe")
                .containsExactly("桌面服务");
        assertThat(result.getApplications()).extracting("tenantId").containsOnly("tenant-a");
        assertThat(result.getApplications()).extracting("appName")
                .containsExactly("工作台");
        assertThat(result.getApplications()).extracting("appUrl")
                .contains("https://tenant-a.example.com");
        assertThat(result.getApplications()).extracting("requestKey").containsExactly(
                RequestKeyDeriver.branchRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11", "pc"));
        assertThat(request().getAdmin().toString()).doesNotContain(PASSWORD);
        assertThat(service.preview(request()).toString()).doesNotContain(PASSWORD);
        assertThat(service.preview(request()).getRoleCount()).isEqualTo(2);
    }

    @Test
    void prepareKeepsUserSelectedAppTypesPerApplication() {
        TenantInfoSaveDTO request = request();
        request.setApplications(java.util.Arrays.asList(
                request.getApplications().get(0),
                new TenantBootstrapApplicationDTO()
                        .setAppType("wap").setAppName("移动工作台").setAppUrl("https://tenant-a.example.com/m")
                        .setRedirectUri("https://tenant-a.example.com/m/callback")
                        .setLogoutRedirectUri("https://tenant-a.example.com/m/logout")));

        TenantBootstrapPlan plan = service.prepare(request);

        assertThat(plan.getApplications()).hasSize(2);
        assertThat(plan.getApplications()).extracting("appType", "bootstrapGroup")
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("pc", "pc"),
                        org.assertj.core.groups.Tuple.tuple("wap", "wap"));
        assertThat(plan.getApplications()).extracting("requestKey").containsExactly(
                RequestKeyDeriver.branchRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11", "pc"),
                RequestKeyDeriver.branchRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11", "wap"));
    }

    @Test
    void rejectMissingAdminBlankUrlAndWrongApplicationCount() {
        TenantInfoSaveDTO request = request();
        request.setAdmin(null);
        assertThatThrownBy(() -> service.prepare(request)).isInstanceOf(RuntimeException.class)
                .hasMessage("租户管理员初始化配置不能为空");

        TenantInfoSaveDTO blankUrl = request();
        blankUrl.getApplications().get(0).setAppUrl("");
        System.out.println("[diag] request apps=" + blankUrl.getApplications().size()
                + " types=" + blankUrl.getApplications().stream().map(a -> a.getAppType()).collect(java.util.stream.Collectors.toList()));
        TenantBootstrapPlan diagPlan = new TenantBootstrapPlanLoader(new TenantBootstrapTemplateCache(), nullRepo()).load();
        System.out.println("[diag] plan apps=" + diagPlan.getApplications().size()
                + " types=" + diagPlan.getApplications().stream().map(a -> a.getAppType()).collect(java.util.stream.Collectors.toList()));
        assertThatThrownBy(() -> service.prepare(blankUrl)).isInstanceOf(RuntimeException.class)
                .hasMessage("应用访问地址不能为空");

        TenantInfoSaveDTO localhost = request();
        localhost.getApplications().get(0).setAppUrl("http://127.0.0.1:8081");
        assertThatThrownBy(() -> service.prepare(localhost)).isInstanceOf(RuntimeException.class)
                .hasMessage("应用访问地址不允许使用本机地址");

        // 向导请求权威：模板外新增应用（wap）合法接受
        TenantInfoSaveDTO extraApp = request();
        extraApp.setApplications(java.util.Arrays.asList(
                extraApp.getApplications().get(0),
                new com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapApplicationDTO()
                        .setAppType("wap").setAppName("移动入口").setRedirectUri("https://tenant-a.example.com/h5/callback")
                        .setLogoutRedirectUri("https://tenant-a.example.com/h5/logout-callback").setAppUrl("https://tenant-a.example.com/h5")));
        TenantBootstrapPlan extraPlan = service.prepare(extraApp);
        assertThat(extraPlan.getApplications()).extracting("bootstrapGroup").containsExactly("pc", "wap");

        // 类型重复拒绝
        TenantInfoSaveDTO duplicateType = request();
        com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapApplicationDTO first =
                duplicateType.getApplications().get(0);
        duplicateType.setApplications(java.util.Arrays.asList(first,
                new com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapApplicationDTO()
                        .setAppType(first.getAppType()).setAppName("重复类型").setRedirectUri("https://tenant-a.example.com/c2")
                        .setLogoutRedirectUri("https://tenant-a.example.com/l2").setAppUrl("https://tenant-a.example.com")));
        assertThatThrownBy(() -> service.prepare(duplicateType)).isInstanceOf(RuntimeException.class)
                .hasMessage("初始化应用类型重复");
    }

    private TenantInfoSaveDTO request() {
        return new TenantInfoSaveDTO()
                .setTenantId("tenant-a")
                .setRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11")
                .setName("Tenant A")
                .setAdmin(new TenantAdminBootstrapDTO().setUsername("tenant-admin").setPassword(PASSWORD))
                .setApplications(Collections.singletonList(
                        new TenantBootstrapApplicationDTO().setAppType("pc").setAppName("工作台").setDescribe("桌面服务")
                                .setRedirectUri("https://tenant-a.example.com/login-callback")
                                .setLogoutRedirectUri("https://tenant-a.example.com/logout-callback").setAppUrl("https://tenant-a.example.com")));
    }
}
