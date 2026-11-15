package com.github.sparkzxl.integration.admin.api.principal.access.ref;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.RoleRef;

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
public class OrganizationRoleRef implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String type;
    private String typeName;
    private String name;
    private List<RoleRef> roleList;
}
