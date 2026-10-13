package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.organization.OrganizationScopeAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationScopePageQuery;
import org.apollo.oauth.administration.api.organization.OrganizationScopeQuery;
import org.apollo.oauth.administration.api.organization.OrganizationScopeResult;
import org.apollo.oauth.administration.api.organization.OrganizationScopeSaveCommand;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * HTTP组织作用域管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpOrganizationScopeAdministrationOperations implements OrganizationScopeAdministrationOperations {

    private static final TypeReference<PageResult<OrganizationScopeResult>> PAGE =
            new TypeReference<PageResult<OrganizationScopeResult>>() {
            };
    private static final TypeReference<List<OrganizationScopeResult>> LIST =
            new TypeReference<List<OrganizationScopeResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpOrganizationScopeAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpOrganizationScopeAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<OrganizationScopeResult> pageOrganizationScopes(OrganizationScopePageQuery query) {
        return executor.postForObject(AdministrationPaths.ORG_SCOPES_PAGE, query, PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationScopeResult> listOrganizationScopes(OrganizationScopeQuery query) {
        return executor.postForObject(AdministrationPaths.ORG_SCOPES_LIST, query, LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveOrganizationScope(OrganizationScopeSaveCommand command) {
        return executor.postForObject(AdministrationPaths.ORG_SCOPES_SAVE, command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteOrganizationScopeById(Long id) {
        return executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.ORG_SCOPES_DELETE, "id", id),
                Boolean.class, null);
    }
}
