package org.apollo.oauth.administration.api.identity;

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
public class RBACResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private String rbacModel;
    private String rbacModelName;
    private RBAC0Result rbac0;
    private RBAC1Result rbac1;
    private RBAC2Result rbac2;
}
