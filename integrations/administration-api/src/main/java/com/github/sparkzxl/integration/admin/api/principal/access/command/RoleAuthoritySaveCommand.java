package com.github.sparkzxl.integration.admin.api.principal.access.command;

import java.io.Serializable;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 角色权限保存命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleAuthoritySaveCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long roleId;
    private String menuType;
    private Set<Long> resourceIds;
    private Set<Long> menuIds;
}
