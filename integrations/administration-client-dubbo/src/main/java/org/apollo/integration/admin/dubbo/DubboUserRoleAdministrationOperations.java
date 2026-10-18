package org.apollo.integration.admin.dubbo;

import org.apollo.integration.admin.api.principal.access.result.UserRoleActionResult;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.integration.admin.api.principal.access.UserRoleAdministrationOperations;
import org.apollo.integration.admin.api.principal.access.command.UserRoleSaveCommand;
import org.springframework.stereotype.Component;

/**
 * Dubbo用户角色管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboUserRoleAdministrationOperations implements UserRoleAdministrationOperations {

    @DubboReference
    private UserRoleAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public UserRoleActionResult cleanEnterpriseRoleAndReSave(UserRoleSaveCommand command) {
        return delegate.cleanEnterpriseRoleAndReSave(command);
    }
}
