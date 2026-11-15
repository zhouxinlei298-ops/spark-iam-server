package com.github.sparkzxl.oauth.administration.principal.domain.query;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * principal 内部 RBAC2 组织角色岗位组合查询条件。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see Rbac2Criteria
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RbacOrganizationRoleStationCriteria {

    /** 组织筛选条件。 */
    private RbacOrganizationCriteria organization;

    /** 角色 ID 列表；列表最多 50 项。 */
    private List<Long> roleIdList;

    /** 岗位 ID 列表；列表最多 50 项。 */
    private List<Long> stationIdList;
}
