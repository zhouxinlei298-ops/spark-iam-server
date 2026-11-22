package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleGroup;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationGroup;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationGroup;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantBootstrapTemplateRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantBootstrapTemplate;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateProvisioningCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldProvisioningCommand;
import org.springframework.stereotype.Component;

/**
 * 新租户初始化契约加载器。
 *
 * <p>读取内置契约并校验引用完整性，禁止模板内置密码和环境地址。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantBootstrapPlanLoader {

    private static final String RESOURCE_ROOT = "json/tenant/";
    /** 平台级标准初始化模板编码（DB 激活行）。 */
    public static final String STANDARD_TEMPLATE_CODE = "standard";

    private final TenantBootstrapTemplateCache templateCache;
    private final TenantBootstrapTemplateRepository bootstrapTemplateRepository;

    /**
     * 加载并校验新租户初始化契约。
     *
     * <p>优先读取平台级激活模板（{@code tenant_bootstrap_template}，部署方在平台管理维护），
     * 未配置或读取失败时回落到 classpath 内置契约，保证任何部署都能完成新租户引导。</p>
     *
     * @return 强类型初始化计划
     */
    public TenantBootstrapPlan load() {
        TenantBootstrapPlan databasePlan = loadFromDatabaseTemplate();
        if (databasePlan != null) {
            return databasePlan;
        }
        return loadFromClasspathContract();
    }

    private TenantBootstrapPlan loadFromDatabaseTemplate() {
        try {
            TenantBootstrapTemplate active = bootstrapTemplateRepository.findActiveByCode(STANDARD_TEMPLATE_CODE);
            if (active == null || StringUtils.isBlank(active.getContent())) {
                return null;
            }
            TenantBootstrapPlan plan = JsonUtils.getJson().toJavaObject(active.getContent(), TenantBootstrapPlan.class);
            validate(plan);
            if (plan.getAdmin() != null && StringUtils.isBlank(plan.getAdmin().getRbacModel())) {
                plan.getAdmin().setRbacModel("RBAC0");
            }
            return plan;
        } catch (Exception e) {
            log.warn("平台级初始化模板读取或校验失败，回落 classpath 内置契约", e);
            return null;
        }
    }

    /**
     * 加载 classpath 内置契约（回落路径；部署未配置平台级模板时使用）。
     *
     * @return 强类型初始化计划
     * @author zhouxinlei
     * @since 2026-11-22
     */
    public TenantBootstrapPlan loadFromClasspathContract() {
        List<RoleGroup> roleGroups = Arrays.asList(parseArray("role-group.json", RoleGroup.class));
        List<StationGroup> stationGroups = Arrays.asList(parseArray("station-group.json", StationGroup.class));
        List<OrganizationGroup> organizationGroups = Arrays.asList(parseArray("organization-group.json", OrganizationGroup.class));
        Role masterRole = JsonUtils.getJson().toJavaObject(json("master-role.json"), Role.class);
        List<Role> roles = Arrays.asList(parseArray("role-init.json", Role.class));
        UserSaveDTO admin = JsonUtils.getJson().toJavaObject(json("user.json"), UserSaveDTO.class);
        List<ApplicationSaveDTO> applications = Arrays.asList(parseArray("application.json", ApplicationSaveDTO.class));
        List<TemplateProvisioningCommand> templates = Arrays.asList(parseArray("template.json", TemplateProvisioningCommand.class));
        List<TemplateFieldProvisioningCommand> templateFields = Arrays.asList(parseArray("template-field.json", TemplateFieldProvisioningCommand.class));

        TenantBootstrapPlan loadedPlan = new TenantBootstrapPlan()
                .setRoleGroups(roleGroups)
                .setStationGroups(stationGroups)
                .setOrganizationGroups(organizationGroups)
                .setMasterRole(masterRole)
                .setRoles(roles)
                .setAdmin(admin)
                .setApplications(applications)
                .setTemplates(templates)
                .setTemplateFields(templateFields);
        validate(loadedPlan);
        if (StringUtils.isBlank(admin.getRbacModel())) {
            admin.setRbacModel("RBAC0");
        }
        return loadedPlan;
    }

    private <T> T[] parseArray(String name, Class<T> type) {
        return JsonUtils.getJson().toJavaList(json(name), type)
                .toArray((T[]) java.lang.reflect.Array.newInstance(type, 0));
    }

    private String json(String name) {
        return templateCache.json(RESOURCE_ROOT + name);
    }

    /**
     * 校验初始化计划契约（引用完整性、重复检测、禁内置密码与环境地址）。
     *
     * <p>供模板管理端在保存前复用同一套契约校验，保证入库内容与引导执行同口径。</p>
     *
     * @param plan 初始化计划参数
     * @author zhouxinlei
     * @since 2026-11-22
     */
    public void validatePlan(TenantBootstrapPlan plan) {
        validate(plan);
    }

    private void validate(TenantBootstrapPlan plan) {
        List<RoleGroup> roleGroups = plan.getRoleGroups();
        List<StationGroup> stationGroups = plan.getStationGroups();
        List<OrganizationGroup> organizationGroups = plan.getOrganizationGroups();
        Role masterRole = plan.getMasterRole();
        List<Role> roles = plan.getRoles();
        UserSaveDTO admin = plan.getAdmin();
        List<ApplicationSaveDTO> applications = plan.getApplications();
        List<TemplateProvisioningCommand> templates = plan.getTemplates();
        List<TemplateFieldProvisioningCommand> templateFields = plan.getTemplateFields();
        ArgumentAssert.notEmpty(roleGroups, "租户初始化角色组不能为空");
        ArgumentAssert.notEmpty(stationGroups, "租户初始化岗位类别不能为空");
        ArgumentAssert.notEmpty(organizationGroups, "租户初始化组织组不能为空");
        ArgumentAssert.notNull(masterRole, "租户初始化管理员角色不能为空");
        // 初始业务角色允许为空：产品内置契约只保留最小可用集，业务角色由部署级模板提供
        ArgumentAssert.notNull(admin, "租户初始化管理员不能为空");
        ArgumentAssert.notEmpty(applications, "租户初始化应用不能为空");
        ArgumentAssert.notEmpty(templates, "租户初始化模板不能为空");
        ArgumentAssert.notEmpty(templateFields, "租户初始化模板字段不能为空");

        Set<String> roleGroupCodes = codes(roleGroups, RoleGroup::getCode, "角色组编码重复");
        Set<String> stationGroupCodes = codes(stationGroups, StationGroup::getCode, "岗位类别编码重复");
        Set<String> organizationGroupCodes = codes(organizationGroups, OrganizationGroup::getCode, "组织组编码重复");
        codes(roles, Role::getCode, "初始化角色编码重复");
        codes(applications, ApplicationSaveDTO::getAppType, "初始化应用类型重复");
        codes(templates, TemplateProvisioningCommand::getTemplateCode, "初始化模板编码重复");

        ArgumentAssert.isTrue(roleGroupCodes.contains(masterRole.getType()), "管理员角色引用的角色组不存在");
        roles.forEach(role -> ArgumentAssert.isTrue(roleGroupCodes.contains(role.getType()),
                "角色「" + role.getCode() + "」引用的角色组不存在"));

        Set<String> allRoleCodes = new HashSet<>(roleGroupCodes);
        allRoleCodes.addAll(roles.stream().map(Role::getCode).collect(Collectors.toSet()));
        stationGroups.forEach(group -> ArgumentAssert.isTrue(
                !allRoleCodes.contains(group.getCode()) || roleGroupCodes.contains(group.getCode()),
                "岗位类别「" + group.getCode() + "」角色引用不一致"));
        organizationGroups.forEach(group -> ArgumentAssert.isTrue(
                !allRoleCodes.contains(group.getCode()) || roleGroupCodes.contains(group.getCode()),
                "组织组「" + group.getCode() + "」角色引用不一致"));

        Set<String> templateCodes = templates.stream().map(TemplateProvisioningCommand::getTemplateCode).collect(Collectors.toSet());
        templateFields.forEach(field -> ArgumentAssert.isTrue(
                templateCodes.contains(field.getTemplateCode()),
                "模板字段「" + field.getFieldCode() + "」引用的模板不存在"));

        ArgumentAssert.isTrue(StringUtils.isNotBlank(masterRole.getCode()), "管理员角色编码不能为空");
        ArgumentAssert.isTrue(StringUtils.isNotBlank(admin.getUsername()), "默认管理员账号不能为空");
        ArgumentAssert.isTrue(StringUtils.isBlank(admin.getPassword()), "初始化模板不允许内置管理员密码");
        ArgumentAssert.isTrue(applications.stream().allMatch(item -> StringUtils.isNotBlank(item.getAppType())
                && StringUtils.isNotBlank(item.getAppName())), "初始化应用类型和名称不能为空");
        ArgumentAssert.isTrue(applications.stream().allMatch(item -> StringUtils.isBlank(item.getAppUrl())),
                "初始化模板不允许内置应用地址");
        // 模板 ID 由 provision 为每个新租户生成（契约中的 templateId 仅是部署级占位，可省略）
    }

    private <T> Set<String> codes(List<T> values, java.util.function.Function<T, String> codeGetter, String duplicateMessage) {
        Set<String> codes = values.stream().map(codeGetter).filter(Objects::nonNull).collect(Collectors.toSet());
        ArgumentAssert.isTrue(codes.size() == values.size(), duplicateMessage);
        codes.forEach(code -> ArgumentAssert.notBlank(code, duplicateMessage));
        return codes;
    }
}
