package com.github.sparkzxl.integration.admin.api.principal.user.query;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC2 组织角色岗位组合查询条件。
 *
 * <p>组织、角色和岗位均为可选，至少提供一个筛选字段。未提供组织时不能同时查询角色和岗位，
 * 避免角色与岗位来自不同组织造成误匹配。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBAC2Query
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationRoleStationQuery implements Serializable {

    private static final long serialVersionUID = -2158565526023172506L;

    /** 组织筛选条件。 */
    private OrganizationQuery organization;

    /** 角色 ID 列表；列表最多 50 项。 */
    private List<Long> roleIdList;

    /** 岗位 ID 列表；列表最多 50 项。 */
    private List<Long> stationIdList;
}
