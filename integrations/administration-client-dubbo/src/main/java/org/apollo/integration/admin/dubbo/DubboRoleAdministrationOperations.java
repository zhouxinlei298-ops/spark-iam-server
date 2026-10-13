package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.access.RoleAdministrationOperations;
import org.apollo.oauth.administration.api.access.RolePageQuery;
import org.apollo.oauth.administration.api.access.RoleQuery;
import org.apollo.oauth.administration.api.access.RoleResult;
import org.apollo.oauth.administration.api.access.RoleSaveCommand;
import org.apollo.oauth.administration.api.access.RoleUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo角色管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboRoleAdministrationOperations implements RoleAdministrationOperations {

    @DubboReference
    private RoleAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<RoleResult> pageRoles(RolePageQuery query) {
        return delegate.pageRoles(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<RoleResult> listRoles(RoleQuery query) {
        return delegate.listRoles(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleResult getRoleById(Long id) {
        return delegate.getRoleById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveRole(RoleSaveCommand command) {
        return delegate.saveRole(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateRole(RoleUpdateCommand command) {
        return delegate.updateRole(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteRoleById(Long id) {
        return delegate.deleteRoleById(id);
    }
}
