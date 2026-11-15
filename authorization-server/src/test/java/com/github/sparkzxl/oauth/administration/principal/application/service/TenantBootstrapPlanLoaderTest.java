package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 租户引导计划Loader测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class TenantBootstrapPlanLoaderTest {

    private final TenantBootstrapPlanLoader loader = new TenantBootstrapPlanLoader(new TenantBootstrapTemplateCache());

    @Test
    void loadActualContractAndValidateReferences() {
        TenantBootstrapPlan plan = loader.load();

        assertThat(plan.getRoleGroups()).hasSize(8);
        assertThat(plan.getOrganizationGroups()).hasSize(7);
        assertThat(plan.getStationGroups()).hasSize(7);
        assertThat(plan.getRoles()).hasSize(3);
        assertThat(plan.getApplications()).hasSize(2);
        assertThat(plan.getTemplates()).hasSize(5);
        assertThat(plan.getTemplateFields()).hasSize(33);
        assertThat(plan.getApplications()).extracting("appType")
                .containsExactlyInAnyOrder("pc", "wap");
        assertThat(plan.getApplications()).extracting("appUrl")
                .containsOnly("");
        assertThat(plan.getAdmin().getPassword()).isBlank();
        assertThat(plan.getAdmin().getRbacModel()).isEqualTo("RBAC0");
        assertThat(plan.getTemplates()).extracting("templateCode")
                .containsExactlyInAnyOrder("organization", "user", "role", "menu", "station");
        assertThat(plan.getTemplateFields()).allSatisfy(field ->
                assertThat(plan.getTemplates()).anyMatch(template ->
                        template.getTemplateCode().equals(field.getTemplateCode())));
    }

    @Test
    void rejectTemplateFieldWithMissingTemplate() {
        assertThatThrownBy(loader("template-field.json", "[{\"templateCode\":\"missing\",\"fieldCode\":\"field\"}]")::load)
                .isInstanceOf(RuntimeException.class)
                .hasMessage("模板字段「field」引用的模板不存在");
    }

    @Test
    void rejectDuplicateTemplateCode() {
        String templates = "[" +
                "{\"templateId\":\"1\",\"templateCode\":\"organization\",\"templateName\":\"组织模板\"}," +
                "{\"templateId\":\"2\",\"templateCode\":\"organization\",\"templateName\":\"组织模板\"}]";
        assertThatThrownBy(loader("template.json", templates)::load)
                .isInstanceOf(RuntimeException.class)
                .hasMessage("初始化模板编码重复");
    }

    private TenantBootstrapPlanLoader loader(String resource, String json) {
        return new TenantBootstrapPlanLoader(new TenantBootstrapTemplateCache() {
            @Override
            public String json(String resourcePath) {
                return ("json/tenant/" + resource).equals(resourcePath) ? json : super.json(resourcePath);
            }
        });
    }
}
