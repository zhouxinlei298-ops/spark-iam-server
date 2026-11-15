package com.github.sparkzxl.oauth.administration.principal.domain.query;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * principal 内部组织查询条件。
 *
 * <p>组织 ID 和组织名称均为可选字段；同时存在时要求命中同一个组织。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see Rbac0Criteria
 * @see RbacOrganizationRoleCriteria
 * @see RbacOrganizationRoleStationCriteria
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RbacOrganizationCriteria {

    /** 组织 ID，精确匹配。 */
    private Long organizationId;

    /** 组织名称，模糊匹配。 */
    private String organizationName;
}
