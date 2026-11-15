package com.github.sparkzxl.oauth.administration.principal.domain.query;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * principal 内部 RBAC0 基本模型查询条件。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RbacDataCriteria
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Rbac0Criteria {

    /** 组织筛选条件。 */
    private RbacOrganizationCriteria organization;

    /** 企业筛选条件。 */
    private RbacEnterpriseCriteria enterprise;

    /** 全局角色 ID 列表；列表最多 50 项。 */
    private List<Long> roleIdList;

    /** 全局岗位 ID 列表；列表最多 50 项。 */
    private List<Long> stationIdList;
}
