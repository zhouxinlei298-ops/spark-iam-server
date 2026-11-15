package com.github.sparkzxl.integration.admin.api.principal.access;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleAuthorityActionResult;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleAuthoritySaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResourceResult;

/**
 * 角色权限管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface RoleAuthorityAdministrationOperations {

    /**
     * 查询角色资源列表。
     *
     * @param roleId   角色ID
     * @param menuType 菜单类型参数
     * @return 处理结果
     */
    RoleResourceResult roleResourceList(Long roleId, String menuType);

    /**
     * 保存角色权限批量。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    RoleAuthorityActionResult saveRoleAuthorityBatch(RoleAuthoritySaveCommand command);
}
