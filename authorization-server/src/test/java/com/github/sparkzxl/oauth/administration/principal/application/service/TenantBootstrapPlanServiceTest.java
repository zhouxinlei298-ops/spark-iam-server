package com.github.sparkzxl.oauth.administration.principal.application.service;

import java.util.Arrays;
import java.util.Collections;

import com.github.sparkzxl.oauth.administration.principal.application.model.TenantAdminBootstrapDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapApplicationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapDefaultVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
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
            new TenantBootstrapTemplateCache()), new com.github.sparkzxl.oauth.administration.shared.contract.application.ApolloClientSpecification());

    @Test
    void defaultPlanHasNoSecretOrEnvironmentUrl() {
        TenantBootstrapDefaultVO result = service.defaultPlan();

        assertThat(result.getAdminUsername()).isEqualTo("admin");
        assertThat(result.getApplications()).hasSize(2)
                .extracting("appType").containsExactlyInAnyOrder("pc", "wap");
        assertThat(result.getApplications()).extracting("appUrl").containsOnly("");
        assertThat(result.getTemplates()).extracting("templateCode")
                .containsExactlyInAnyOrder("organization", "user", "role", "menu", "station");
        assertThat(result.getRoleGroupCount()).isEqualTo(8);
        assertThat(result.getOrganizationGroupCount()).isEqualTo(7);
        assertThat(result.getStationGroupCount()).isEqualTo(7);
        assertThat(String.valueOf(result)).doesNotContain(PASSWORD);
    }

    @Test
    void prepareAppliesAdminAndApplicationsWithoutExposingPassword() {
        TenantBootstrapPlan result = service.prepare(request());

        assertThat(result.getAdmin().getUsername()).isEqualTo("tenant-admin");
        assertThat(result.getAdmin().getPassword()).isEqualTo(PASSWORD);
        assertThat(result.getAdmin().getPhoneNumber()).isNotBlank();
        assertThat(result.getApplications()).hasSize(2);
        assertThat(result.getApplications()).extracting("appType").containsOnly("server");
        assertThat(result.getApplications()).extracting("bootstrapGroup").containsExactlyInAnyOrder("pc", "wap");
        assertThat(result.getApplications()).extracting("redirectUri").doesNotContain("https://tenant-a.example.com");
        assertThat(service.preview(request()).getApplications()).extracting("describe")
                .containsExactlyInAnyOrder("桌面服务", "移动服务");
        assertThat(result.getApplications()).extracting("tenantId").containsOnly("tenant-a");
        assertThat(result.getApplications()).extracting("appName")
                .containsExactlyInAnyOrder("工作台", "移动入口");
        assertThat(result.getApplications()).extracting("appUrl")
                .contains("https://tenant-a.example.com", "https://tenant-a.example.com/h5");
        assertThat(result.getApplications()).extracting("requestKey").containsExactlyInAnyOrder(
                RequestKeyDeriver.branchRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11", "pc"),
                RequestKeyDeriver.branchRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11", "wap"));
        assertThat(request().getAdmin().toString()).doesNotContain(PASSWORD);
        assertThat(service.preview(request()).toString()).doesNotContain(PASSWORD);
        assertThat(service.preview(request()).getRoleCount()).isEqualTo(5);
    }

    @Test
    void rejectMissingAdminBlankUrlAndWrongApplicationCount() {
        TenantInfoSaveDTO request = request();
        request.setAdmin(null);
        assertThatThrownBy(() -> service.prepare(request)).isInstanceOf(RuntimeException.class)
                .hasMessage("租户管理员初始化配置不能为空");

        TenantInfoSaveDTO blankUrl = request();
        blankUrl.getApplications().get(0).setAppUrl("");
        assertThatThrownBy(() -> service.prepare(blankUrl)).isInstanceOf(RuntimeException.class)
                .hasMessage("应用访问地址不能为空");

        TenantInfoSaveDTO localhost = request();
        localhost.getApplications().get(0).setAppUrl("http://127.0.0.1:8081");
        assertThatThrownBy(() -> service.prepare(localhost)).isInstanceOf(RuntimeException.class)
                .hasMessage("应用访问地址不允许使用本机地址");

        TenantInfoSaveDTO wrongCount = request();
        wrongCount.setApplications(Collections.singletonList(wrongCount.getApplications().get(0)));
        assertThatThrownBy(() -> service.prepare(wrongCount)).isInstanceOf(RuntimeException.class)
                .hasMessage("租户应用初始化配置必须与模板一一对应");
    }

    private TenantInfoSaveDTO request() {
        return new TenantInfoSaveDTO()
                .setTenantId("tenant-a")
                .setRequestKey("6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11")
                .setName("Tenant A")
                .setAdmin(new TenantAdminBootstrapDTO().setUsername("tenant-admin").setPassword(PASSWORD))
                .setApplications(Arrays.asList(
                        new TenantBootstrapApplicationDTO().setAppType("pc").setAppName("工作台").setDescribe("桌面服务")
                                .setRedirectUri("https://tenant-a.example.com/login-callback")
                                .setLogoutRedirectUri("https://tenant-a.example.com/logout-callback").setAppUrl("https://tenant-a.example.com"),
                        new TenantBootstrapApplicationDTO().setAppType("wap").setAppName("移动入口").setDescribe("移动服务")
                                .setRedirectUri("https://tenant-a.example.com/h5/login-callback")
                                .setLogoutRedirectUri("https://tenant-a.example.com/h5/logout-callback").setAppUrl("https://tenant-a.example.com/h5")));
    }
}
