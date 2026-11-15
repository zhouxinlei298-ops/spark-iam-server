package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.google.common.collect.Lists;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBAC0DTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBACDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.oauth.application.port.ApplicationProvisioningPort;
import com.github.sparkzxl.oauth.administration.platform.application.port.PlatformTemplateProvisioningPort;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantBootstrapPlan;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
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
    private final PlatformTemplateProvisioningPort platformTemplateProvisioningPort;
    private final UserService userService;
    private final ApplicationProvisioningPort applicationProvisioningPort;
    private final PrincipalDefaultsService principalDefaultsService;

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

        plan.getApplications().forEach(applicationProvisioningPort::provision);

        platformTemplateProvisioningPort.provision(plan.getTemplates(), plan.getTemplateFields());

        // 初始化默认主体数据：即使模板未覆盖组织/岗位/角色，新租户也始终有可用的默认 RBAC 选项
        principalDefaultsService.ensureDefaults();
    }
}
