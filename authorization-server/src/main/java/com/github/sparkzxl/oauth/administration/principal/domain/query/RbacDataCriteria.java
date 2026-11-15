package com.github.sparkzxl.oauth.administration.principal.domain.query;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * principal 内部 RBAC 权限模型查询条件。
 *
 * <p>{@code rbacModel} 决定唯一激活的条件分支；该类型只用于进程内查询，
 * 不得作为跨进程公开契约发布。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see Rbac0Criteria
 * @see Rbac1Criteria
 * @see Rbac2Criteria
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RbacDataCriteria {

    /** 权限模型编码，只允许 RBAC0、RBAC1、RBAC2。 */
    private String rbacModel;

    /** RBAC0 查询条件。 */
    private Rbac0Criteria rbac0;

    /** RBAC1 查询条件。 */
    private Rbac1Criteria rbac1;

    /** RBAC2 查询条件。 */
    private Rbac2Criteria rbac2;
}
