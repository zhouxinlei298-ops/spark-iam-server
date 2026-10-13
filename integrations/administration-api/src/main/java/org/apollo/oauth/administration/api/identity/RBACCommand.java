package org.apollo.oauth.administration.api.identity;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RBAC命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RBACCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private RBAC0Command rbac0;
    private RBAC2Command rbac2;
}
