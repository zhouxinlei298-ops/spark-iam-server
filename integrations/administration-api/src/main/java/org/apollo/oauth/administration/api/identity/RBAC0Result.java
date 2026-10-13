package org.apollo.oauth.administration.api.identity;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apollo.oauth.administration.api.access.RoleResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseResult;
import org.apollo.oauth.administration.api.organization.OrganizationResult;
import org.apollo.oauth.administration.api.organization.StationResult;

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
public class RBAC0Result implements Serializable {

    private static final long serialVersionUID = 1L;

    private OrganizationResult organization;
    private EnterpriseResult enterprise;
    private List<RoleResult> roleList;
    private List<StationResult> stationList;
}
