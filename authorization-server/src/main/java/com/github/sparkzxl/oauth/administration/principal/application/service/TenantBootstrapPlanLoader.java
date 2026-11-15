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
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleGroup;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationGroup;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationGroup;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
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
@Component
@RequiredArgsConstructor
public class TenantBootstrapPlanLoader {

    private static final String RESOURCE_ROOT = "json/tenant/";

    private final TenantBootstrapTemplateCache templateCache;

    /**
     * 加载并校验新租户初始化契约。
     *
     * @return 强类型初始化计划
     */
    public TenantBootstrapPlan load() {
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
        ArgumentAssert.notEmpty(stationGroups, "租户初始化岗位组不能为空");
        ArgumentAssert.notEmpty(organizationGroups, "租户初始化组织组不能为空");
        ArgumentAssert.notNull(masterRole, "租户初始化管理员角色不能为空");
        ArgumentAssert.notEmpty(roles, "租户初始化角色不能为空");
        ArgumentAssert.notNull(admin, "租户初始化管理员不能为空");
        ArgumentAssert.notEmpty(applications, "租户初始化应用不能为空");
        ArgumentAssert.notEmpty(templates, "租户初始化模板不能为空");
        ArgumentAssert.notEmpty(templateFields, "租户初始化模板字段不能为空");

        Set<String> roleGroupCodes = codes(roleGroups, RoleGroup::getCode, "角色组编码重复");
        Set<String> stationGroupCodes = codes(stationGroups, StationGroup::getCode, "岗位组编码重复");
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
                "岗位组「" + group.getCode() + "」角色引用不一致"));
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
        ArgumentAssert.isTrue(templates.stream().allMatch(item -> StringUtils.isNotBlank(item.getTemplateId())),
                "初始化模板ID不能为空");
    }

    private <T> Set<String> codes(List<T> values, java.util.function.Function<T, String> codeGetter, String duplicateMessage) {
        Set<String> codes = values.stream().map(codeGetter).filter(Objects::nonNull).collect(Collectors.toSet());
        ArgumentAssert.isTrue(codes.size() == values.size(), duplicateMessage);
        codes.forEach(code -> ArgumentAssert.notBlank(code, duplicateMessage));
        return codes;
    }
}
