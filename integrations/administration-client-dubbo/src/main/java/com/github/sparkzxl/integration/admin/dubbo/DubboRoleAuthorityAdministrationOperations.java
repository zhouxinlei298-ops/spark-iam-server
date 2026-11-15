package com.github.sparkzxl.integration.admin.dubbo;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleAuthorityActionResult;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAuthorityAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleAuthoritySaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResourceResult;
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
    public RoleAuthorityActionResult saveRoleAuthorityBatch(RoleAuthoritySaveCommand command) {
        return delegate.saveRoleAuthorityBatch(command);
    }
}
