package com.github.sparkzxl.integration.admin.api.principal.user.query;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC 权限模型查询条件。
 *
 * <p>{@code rbacModel} 决定唯一激活的条件分支；三个分支对象不能同时存在。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see RBAC0Query
 * @see RBAC1Query
 * @see RBAC2Query
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RBACDataQuery implements Serializable {

    private static final long serialVersionUID = 1015998375390160531L;

    /** 权限模型编码，只允许 RBAC0、RBAC1、RBAC2。 */
    private String rbacModel;

    /** RBAC0 查询条件。 */
    private RBAC0Query rbac0;

    /** RBAC1 查询条件。 */
    private RBAC1Query rbac1;

    /** RBAC2 查询条件。 */
    private RBAC2Query rbac2;
}
