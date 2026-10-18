package org.apollo.oauth.administration.principal.domain.query;

import java.util.List;
import org.apollo.oauth.administration.principal.domain.model.*;

/** principal 提供的同步关联读取，供 RBAC/成员展示使用；沿用原 SQL 租户过滤，缺失为空，数据源异常直接传播。 */
public interface RbacMembershipQuery {
    EnterpriseMembershipSnapshot getEnterpriseByUserId(Long userId, long organizationId);
    List<RoleMembershipSnapshot> roleListByUserId(Long userId, long organizationId);
    List<StationMembershipSnapshot> stationListByUserId(Long userId, long organizationId);
}
