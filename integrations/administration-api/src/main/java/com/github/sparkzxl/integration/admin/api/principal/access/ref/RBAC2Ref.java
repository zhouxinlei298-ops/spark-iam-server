package com.github.sparkzxl.integration.admin.api.principal.access.ref;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC2结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RBAC2Ref implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 数据
     */
    private OrganizationRoleStationRef data;
    /**
     * 数据列表
     */
    private List<OrganizationRoleStationRef> dataList;
}
