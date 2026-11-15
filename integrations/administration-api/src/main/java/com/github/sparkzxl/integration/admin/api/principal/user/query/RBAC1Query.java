package com.github.sparkzxl.integration.admin.api.principal.user.query;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC1 角色分层模型查询条件。
 *
 * <p>每个元素表示一个组织角色组合，匹配方式由 {@link MatchMode} 决定。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBACDataQuery
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RBAC1Query implements Serializable {

    private static final long serialVersionUID = 2116260382937025185L;

    /** 组织角色组合列表；列表最多 50 项。 */
    private List<OrganizationRoleQuery> organizationList;

    /** 组合之间命中任意一项或全部命中。 */
    @Builder.Default
    private MatchMode organizationMatchMode = MatchMode.ANY;
}
