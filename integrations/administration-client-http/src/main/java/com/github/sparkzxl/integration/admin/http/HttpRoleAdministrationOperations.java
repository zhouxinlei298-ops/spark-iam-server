package com.github.sparkzxl.integration.admin.http;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleActionResult;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleWriteResult;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import com.github.sparkzxl.integration.admin.http.internal.AdministrationPaths;
import com.github.sparkzxl.integration.admin.http.internal.HttpInvocationExecutor;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RolePageQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RoleQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResult;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;

/**
 * HTTP角色管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpRoleAdministrationOperations implements RoleAdministrationOperations {

    private static final TypeReference<PageResult<RoleResult>> PAGE =
            new TypeReference<PageResult<RoleResult>>() {
            };
    private static final TypeReference<List<RoleResult>> LIST =
            new TypeReference<List<RoleResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpRoleAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpRoleAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<RoleResult> pageRoles(RolePageQuery query) {
        return executor.postForObject(AdministrationPaths.ROLES_PAGE, query, PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<RoleResult> listRoles(RoleQuery query) {
        return executor.postForObject(AdministrationPaths.ROLES_LIST, query, LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleResult getRoleById(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.ROLES_BY_ID, "id", id),
                RoleResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleWriteResult saveRole(RoleSaveCommand command) {
        return RoleWriteResult.of(executor.postForObject(AdministrationPaths.ROLES_SAVE, command, Long.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleWriteResult updateRole(RoleUpdateCommand command) {
        return RoleWriteResult.of(executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.ROLES_UPDATE, "id", idOf(command)),
                command, Long.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleActionResult deleteRoleById(Long id) {
        return RoleActionResult.of(executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.ROLES_DELETE, "id", id),
                Boolean.class, null));
    }

    private static long idOf(RoleUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("role update requires an id");
        }
        return command.getId();
    }
}
