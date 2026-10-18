package org.apollo.integration.admin.api.principal.access.ref;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apollo.integration.admin.api.principal.access.ref.RoleRef;
import org.apollo.integration.admin.api.principal.enterprise.ref.EnterpriseRef;
import org.apollo.integration.admin.api.principal.organization.ref.OrganizationRef;
import org.apollo.integration.admin.api.principal.organization.ref.StationRef;

/**
 * RBAC0结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RBAC0Ref implements Serializable {

    private static final long serialVersionUID = 1L;

    private OrganizationRef organization;
    private EnterpriseRef enterprise;
    private List<RoleRef> roleList;
    private List<StationRef> stationList;
}
