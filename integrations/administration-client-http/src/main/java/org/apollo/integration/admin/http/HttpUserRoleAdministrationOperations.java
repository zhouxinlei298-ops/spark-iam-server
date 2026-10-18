package org.apollo.integration.admin.http;

import org.apollo.integration.admin.api.principal.access.result.UserRoleActionResult;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.integration.admin.api.principal.access.UserRoleAdministrationOperations;
import org.apollo.integration.admin.api.principal.access.command.UserRoleSaveCommand;

/**
 * HTTP用户角色管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpUserRoleAdministrationOperations implements UserRoleAdministrationOperations {

    private final HttpInvocationExecutor executor;

    /**
     * HttpUserRoleAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpUserRoleAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserRoleActionResult cleanEnterpriseRoleAndReSave(UserRoleSaveCommand command) {
        return UserRoleActionResult.of(executor.postForObject(AdministrationPaths.USER_ROLES_ENTERPRIRE_RESET, command, Boolean.class));
    }
}
