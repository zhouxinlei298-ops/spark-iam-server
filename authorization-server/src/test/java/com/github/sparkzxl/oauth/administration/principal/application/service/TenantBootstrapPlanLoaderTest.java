package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantBootstrapTemplateRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantBootstrapTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 租户引导计划Loader测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class TenantBootstrapPlanLoaderTest {

    private final TenantBootstrapTemplateRepository repository = mock(TenantBootstrapTemplateRepository.class);
    private final TenantBootstrapPlanLoader loader =
            new TenantBootstrapPlanLoader(new TenantBootstrapTemplateCache(), repository);

    @BeforeEach
    void setUp() {
        // 默认无平台级激活模板：走 classpath 内置契约
        when(repository.findActiveByCode("standard")).thenReturn(null);
    }

    @Test
    void loadActualContractAndValidateReferences() {
        TenantBootstrapPlan plan = loader.load();

        assertThat(plan.getRoleGroups()).hasSize(1);
        assertThat(plan.getOrganizationGroups()).hasSize(1);
        assertThat(plan.getStationGroups()).hasSize(1);
        assertThat(plan.getRoles()).isEmpty();
        assertThat(plan.getTemplateFields()).extracting("fieldCode")
                .containsExactlyInAnyOrder("idNumber", "registrationType");
        assertThat(plan.getApplications()).hasSize(1);
        assertThat(plan.getTemplates()).hasSize(5);
        assertThat(plan.getTemplateFields()).hasSize(2);
        assertThat(plan.getApplications()).extracting("appType").containsExactly("pc");
        assertThat(plan.getApplications()).extracting("appUrl")
                .containsOnly("");
        assertThat(plan.getAdmin().getPassword()).isBlank();
        assertThat(plan.getAdmin().getRbacModel()).isEqualTo("RBAC0");
        assertThat(plan.getRoleGroups()).extracting("code").containsOnly("default");
        assertThat(plan.getMasterRole().getType()).isEqualTo("default");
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

    @Test
    void loadFromActivatedDatabaseTemplateWhenPresent() {
        String content = "{\"organizationGroups\":[{\"code\":\"default\",\"name\":\"默认类别\",\"type\":\"0\",\"sort\":0,\"status\":true}],"
                + "\"roleGroups\":[{\"code\":\"default\",\"name\":\"默认类别\",\"sort\":0,\"status\":true}],"
                + "\"stationGroups\":[{\"code\":\"default\",\"name\":\"默认类别\",\"sort\":0,\"status\":true}],"
                + "\"masterRole\":{\"type\":\"default\",\"code\":\"admin_role\",\"name\":\"管理员角色\",\"status\":true,\"editStatus\":false},"
                + "\"roles\":[],\"admin\":{\"userType\":\"master\",\"rbac_model\":\"RBAC0\",\"username\":\"admin\",\"name\":\"管理员\",\"status\":true},"
                + "\"applications\":\"NONE\"}";
        // applications 走 classpath 回落场景不可行——内容 JSON 必须完整；此处构造完整最小计划
        String full = content.replace("\"applications\":\"NONE\"",
                "\"applications\":[{\"appName\":\"PC应用\",\"appType\":\"pc\",\"describe\":\"d\",\"status\":true}]");
        when(repository.findActiveByCode("standard")).thenReturn(new TenantBootstrapTemplate()
                .setTemplateCode("standard").setContent(full));
        TenantBootstrapPlan plan = loader.load();
        assertThat(plan.getOrganizationGroups()).hasSize(1);
        assertThat(plan.getMasterRole().getType()).isEqualTo("default");
        assertThat(plan.getAdmin().getUsername()).isEqualTo("admin");
    }

    private TenantBootstrapPlanLoader loader(String resource, String json) {
        return new TenantBootstrapPlanLoader(new TenantBootstrapTemplateCache() {
            @Override
            public String json(String resourcePath) {
                return ("json/tenant/" + resource).equals(resourcePath) ? json : super.json(resourcePath);
            }
        }, repository);
    }
}
