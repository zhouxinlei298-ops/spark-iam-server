package com.github.sparkzxl.oauth.administration.principal.application.model;

import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleGroup;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationGroup;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationGroup;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateProvisioningCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldProvisioningCommand;

/**
 * 新租户强类型初始化计划。
 *
 * <p>承载租户初始化所需的默认组、角色、管理员、应用和模板契约，替代分散解析 JSON。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@lombok.Data
@lombok.experimental.Accessors(chain = true)
public class TenantBootstrapPlan {

    private List<RoleGroup> roleGroups;
    private List<StationGroup> stationGroups;
    private List<OrganizationGroup> organizationGroups;
    private Role masterRole;
    private List<Role> roles;
    private UserSaveDTO admin;
    private List<ApplicationSaveDTO> applications;
    private List<TemplateProvisioningCommand> templates;
    private List<TemplateFieldProvisioningCommand> templateFields;
}
