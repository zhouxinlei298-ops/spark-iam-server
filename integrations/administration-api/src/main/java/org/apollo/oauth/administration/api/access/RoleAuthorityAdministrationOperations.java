package org.apollo.oauth.administration.api.access;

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
    Boolean saveRoleAuthorityBatch(RoleAuthoritySaveCommand command);
}
