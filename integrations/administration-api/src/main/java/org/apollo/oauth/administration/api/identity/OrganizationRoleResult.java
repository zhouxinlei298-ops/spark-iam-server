package org.apollo.oauth.administration.api.identity;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apollo.oauth.administration.api.access.RoleResult;

/**
 * 组织角色结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationRoleResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String type;
    private String typeName;
    private String name;
    private List<RoleResult> roleList;
}
