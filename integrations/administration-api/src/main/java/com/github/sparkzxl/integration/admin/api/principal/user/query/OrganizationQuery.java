package com.github.sparkzxl.integration.admin.api.principal.user.query;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 组织查询条件。
 *
 * <p>组织 ID 和组织名称均为可选字段；只传其中一个时按该字段过滤，
 * 同时传入时要求命中同一个组织。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBAC0Query
 * @see OrganizationRoleQuery
 * @see OrganizationRoleStationQuery
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationQuery implements Serializable {

    private static final long serialVersionUID = -7826140047095273526L;

    /** 组织 ID，精确匹配。 */
    private Long organizationId;

    /** 组织名称，模糊匹配。 */
    private String organizationName;
}
