package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.access.RoleAdministrationOperations;
import org.apollo.oauth.administration.api.access.RolePageQuery;
import org.apollo.oauth.administration.api.access.RoleQuery;
import org.apollo.oauth.administration.api.access.RoleResult;
import org.apollo.oauth.administration.api.access.RoleSaveCommand;
import org.apollo.oauth.administration.api.access.RoleUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;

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
    public Long saveRole(RoleSaveCommand command) {
        return executor.postForObject(AdministrationPaths.ROLES_SAVE, command, Long.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateRole(RoleUpdateCommand command) {
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.ROLES_UPDATE, "id", idOf(command)),
                command, Long.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteRoleById(Long id) {
        return executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.ROLES_DELETE, "id", id),
                Boolean.class, null);
    }

    private static long idOf(RoleUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("role update requires an id");
        }
        return command.getId();
    }
}
