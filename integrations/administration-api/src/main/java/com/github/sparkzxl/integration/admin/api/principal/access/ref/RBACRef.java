package com.github.sparkzxl.integration.admin.api.principal.access.ref;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RBACRef implements Serializable {

    private static final long serialVersionUID = 1L;

    private String rbacModel;
    private String rbacModelName;
    private RBAC0Ref rbac0;
    private RBAC1Ref rbac1;
    private RBAC2Ref rbac2;
}
