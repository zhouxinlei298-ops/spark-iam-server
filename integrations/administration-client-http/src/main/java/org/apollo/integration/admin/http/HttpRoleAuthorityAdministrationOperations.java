package org.apollo.integration.admin.http;

import java.util.HashMap;
import java.util.Map;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.access.RoleAuthorityAdministrationOperations;
import org.apollo.oauth.administration.api.access.RoleAuthoritySaveCommand;
import org.apollo.oauth.administration.api.access.RoleResourceResult;

/**
 * HTTP角色权限管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpRoleAuthorityAdministrationOperations implements RoleAuthorityAdministrationOperations {

    private final HttpInvocationExecutor executor;

    /**
     * HttpRoleAuthorityAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpRoleAuthorityAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleResourceResult roleResourceList(Long roleId, String menuType) {
        Map<String, Object> params = new HashMap<>();
        params.put("roleId", roleId);
        params.put("menuType", menuType);
        return executor.getForObject(AdministrationPaths.ROLE_AUTHORITY_LIST, RoleResourceResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveRoleAuthorityBatch(RoleAuthoritySaveCommand command) {
        return executor.postForObject(AdministrationPaths.ROLE_AUTHORITY_BATCH_SAVE, command, Boolean.class);
    }
}
