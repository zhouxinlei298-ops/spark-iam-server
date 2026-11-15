package com.github.sparkzxl.integration.admin.api.principal.user.query;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC1 组织角色组合查询条件。
 *
 * <p>组织条件和角色列表均为可选，至少提供一个筛选字段；组织和角色属于同一个组合。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBAC1Query
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationRoleQuery implements Serializable {

    private static final long serialVersionUID = 8317543733832599214L;

    /** 组织筛选条件。 */
    private OrganizationQuery organization;

    /** 角色 ID 列表；列表最多 50 项。 */
    private List<Long> roleIdList;
}
