package org.apollo.oauth.administration.platform.application.model;

import java.util.List;
import org.apollo.oauth.administration.access.infrastructure.entity.Role;
import org.apollo.oauth.administration.access.infrastructure.entity.RoleGroup;
import org.apollo.oauth.administration.application.application.model.ApplicationSaveDTO;
import org.apollo.oauth.administration.identity.application.model.UserSaveDTO;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationGroup;
import org.apollo.oauth.administration.organization.infrastructure.entity.StationGroup;
import org.apollo.oauth.administration.platform.infrastructure.entity.Template;
import org.apollo.oauth.administration.platform.infrastructure.entity.TemplateField;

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
    private List<Template> templates;
    private List<TemplateField> templateFields;
}
