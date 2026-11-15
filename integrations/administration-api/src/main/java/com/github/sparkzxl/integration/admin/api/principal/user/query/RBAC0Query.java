package com.github.sparkzxl.integration.admin.api.principal.user.query;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC0 基本模型查询条件。
 *
 * <p>组织、企业、角色和岗位条件均为可选，至少提供一个筛选字段；不同条件组之间按 AND 组合。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBACDataQuery
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RBAC0Query implements Serializable {

    private static final long serialVersionUID = 929938777234578304L;

    /** 组织筛选条件，可只传组织 ID 或组织名称。 */
    private OrganizationQuery organization;

    /** 企业筛选条件，可只传信用代码或企业名称。 */
    private EnterpriseQuery enterprise;

    /** 全局角色 ID 列表；列表最多 50 项。 */
    private List<Long> roleIdList;

    /** 全局岗位 ID 列表；列表最多 50 项。 */
    private List<Long> stationIdList;
}
