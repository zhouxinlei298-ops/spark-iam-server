package com.github.sparkzxl.integration.admin.http;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleAuthorityActionResult;
import java.util.HashMap;
import java.util.Map;
import com.github.sparkzxl.integration.admin.http.internal.AdministrationPaths;
import com.github.sparkzxl.integration.admin.http.internal.HttpInvocationExecutor;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAuthorityAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleAuthoritySaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResourceResult;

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
    public RoleAuthorityActionResult saveRoleAuthorityBatch(RoleAuthoritySaveCommand command) {
        return RoleAuthorityActionResult.of(executor.postForObject(AdministrationPaths.ROLE_AUTHORITY_BATCH_SAVE, command, Boolean.class));
    }
}
