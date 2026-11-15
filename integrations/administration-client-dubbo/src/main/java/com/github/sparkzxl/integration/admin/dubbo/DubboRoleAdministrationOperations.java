package com.github.sparkzxl.integration.admin.dubbo;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleActionResult;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleWriteResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RolePageQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RoleQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResult;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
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
    public RoleWriteResult saveRole(RoleSaveCommand command) {
        return delegate.saveRole(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleWriteResult updateRole(RoleUpdateCommand command) {
        return delegate.updateRole(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleActionResult deleteRoleById(Long id) {
        return delegate.deleteRoleById(id);
    }
}
