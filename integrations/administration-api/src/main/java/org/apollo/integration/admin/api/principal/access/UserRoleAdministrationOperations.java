package org.apollo.integration.admin.api.principal.access;

import org.apollo.integration.admin.api.principal.access.result.UserRoleActionResult;
import org.apollo.integration.admin.api.principal.access.command.UserRoleSaveCommand;

/**
 * 用户角色管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface UserRoleAdministrationOperations {

    /**
     * clean企业角色AndRe保存。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    UserRoleActionResult cleanEnterpriseRoleAndReSave(UserRoleSaveCommand command);
}
