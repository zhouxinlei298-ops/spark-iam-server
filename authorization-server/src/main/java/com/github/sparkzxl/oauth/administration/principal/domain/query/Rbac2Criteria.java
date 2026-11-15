package com.github.sparkzxl.oauth.administration.principal.domain.query;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * principal 内部 RBAC2 角色限制模型查询条件。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RbacDataCriteria
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Rbac2Criteria {

    /** 组织角色岗位组合列表；列表最多 50 项。 */
    private List<RbacOrganizationRoleStationCriteria> dataList;

    /** 组合之间命中任意一项或全部命中。 */
    @Builder.Default
    private RbacMatchMode organizationMatchMode = RbacMatchMode.ANY;
}
