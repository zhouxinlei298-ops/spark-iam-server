package com.github.sparkzxl.integration.admin.api.principal.user.query;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC2 角色限制模型查询条件。
 *
 * <p>每个元素表示一个组织角色岗位组合，匹配方式由 {@link MatchMode} 决定。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBACDataQuery
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RBAC2Query implements Serializable {

    private static final long serialVersionUID = -7425524789638438690L;

    /** 组织角色岗位组合列表；列表最多 50 项。 */
    private List<OrganizationRoleStationQuery> dataList;

    /** 组合之间命中任意一项或全部命中。 */
    @Builder.Default
    private MatchMode organizationMatchMode = MatchMode.ANY;
}
