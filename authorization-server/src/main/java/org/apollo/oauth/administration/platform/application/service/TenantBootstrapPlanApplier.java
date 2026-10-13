package org.apollo.oauth.administration.platform.application.service;

import com.google.common.collect.Lists;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.access.application.model.RBAC0DTO;
import org.apollo.oauth.administration.access.application.model.RBACDTO;
import org.apollo.oauth.administration.access.domain.repository.RoleGroupRepository;
import org.apollo.oauth.administration.access.domain.repository.RoleRepository;
import org.apollo.oauth.administration.access.infrastructure.entity.Role;
import org.apollo.oauth.administration.access.infrastructure.entity.RoleGroup;
import org.apollo.oauth.administration.application.application.model.ApplicationSaveDTO;
import org.apollo.oauth.administration.application.application.service.ApplicationService;
import org.apollo.oauth.administration.identity.application.model.UserSaveDTO;
import org.apollo.oauth.administration.identity.application.service.UserService;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationGroupRepository;
import org.apollo.oauth.administration.organization.domain.repository.StationGroupRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationGroup;
import org.apollo.oauth.administration.organization.infrastructure.entity.StationGroup;
import org.apollo.oauth.administration.platform.application.model.TenantBootstrapPlan;
import org.apollo.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import org.apollo.oauth.administration.platform.domain.repository.TemplateRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.Template;
import org.apollo.oauth.administration.platform.infrastructure.entity.TemplateField;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantInfo;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 新租户初始化计划执行器。
 *
 * <p>只执行已经通过契约校验的计划，并强制加入租户保存事务。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@RequiredArgsConstructor
public class TenantBootstrapPlanApplier {

    private final RoleRepository roleRepository;
    private final RoleGroupRepository roleGroupRepository;
    private final StationGroupRepository stationGroupRepository;
    private final OrganizationGroupRepository organizationGroupRepository;
    private final TemplateRepository templateRepository;
    private final TemplateFieldRepository templateFieldRepository;
    private final UserService userService;
    private final ApplicationService applicationService;

    /**
     * 在当前租户保存事务中初始化默认数据。
     *
     * @param tenantInfo 已保存的租户
     * @param plan       已校验的初始化计划
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void apply(TenantInfo tenantInfo, TenantBootstrapPlan plan) {
        roleGroupRepository.saveBatch(plan.getRoleGroups());
        stationGroupRepository.saveBatch(plan.getStationGroups());
        organizationGroupRepository.saveBatch(plan.getOrganizationGroups());

        Role masterRole = plan.getMasterRole();
        roleRepository.save(masterRole);
        roleRepository.saveBatch(plan.getRoles());

        UserSaveDTO admin = plan.getAdmin();
        RBACDTO rbacDto = new RBACDTO();
        RBAC0DTO rbac0Dto = new RBAC0DTO();
        rbac0Dto.setRoleIdList(Lists.newArrayList(masterRole.getId()));
        rbacDto.setRbac0(rbac0Dto);
        admin.setRbacData(rbacDto);
        userService.save(admin);

        plan.getApplications().forEach(applicationService::save);

        List<Template> templates = plan.getTemplates();
        templateRepository.saveBatch(templates);
        Map<String, String> templateIds = templates.stream()
                .collect(Collectors.toMap(Template::getTemplateCode, Template::getTemplateId));
        List<TemplateField> fields = plan.getTemplateFields();
        fields.forEach(field -> field.setTemplateId(templateIds.get(field.getTemplateCode())));
        templateFieldRepository.saveBatch(fields);
    }
}
