package org.apollo.integration.admin.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.identity.UserRoleAdministrationOperations;
import org.apollo.oauth.administration.api.identity.UserRoleSaveCommand;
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
    public Boolean cleanEnterpriseRoleAndReSave(UserRoleSaveCommand command) {
        return delegate.cleanEnterpriseRoleAndReSave(command);
    }
}
