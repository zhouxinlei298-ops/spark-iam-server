package com.github.sparkzxl.integration.admin.api.principal.access.ref;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC授权关联标识引用；仅包含组织、角色与岗位标识，不携带聚合写模型。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RBACAssignmentRef implements Serializable {

    private static final long serialVersionUID = 1L;

    private RBAC0AssignmentRef rbac0;
    private RBAC2AssignmentRef rbac2;
}
