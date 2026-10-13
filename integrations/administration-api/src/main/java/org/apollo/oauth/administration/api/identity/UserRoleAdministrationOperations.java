package org.apollo.oauth.administration.api.identity;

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
    Boolean cleanEnterpriseRoleAndReSave(UserRoleSaveCommand command);
}
