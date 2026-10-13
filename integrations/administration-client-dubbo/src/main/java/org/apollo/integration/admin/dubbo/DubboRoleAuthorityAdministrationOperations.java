package org.apollo.integration.admin.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.access.RoleAuthorityAdministrationOperations;
import org.apollo.oauth.administration.api.access.RoleAuthoritySaveCommand;
import org.apollo.oauth.administration.api.access.RoleResourceResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo角色权限管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboRoleAuthorityAdministrationOperations implements RoleAuthorityAdministrationOperations {

    @DubboReference
    private RoleAuthorityAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleResourceResult roleResourceList(Long roleId, String menuType) {
        return delegate.roleResourceList(roleId, menuType);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveRoleAuthorityBatch(RoleAuthoritySaveCommand command) {
        return delegate.saveRoleAuthorityBatch(command);
    }
}
