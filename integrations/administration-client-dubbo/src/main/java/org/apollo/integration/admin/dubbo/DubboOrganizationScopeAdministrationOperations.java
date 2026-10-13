package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.organization.OrganizationScopeAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationScopePageQuery;
import org.apollo.oauth.administration.api.organization.OrganizationScopeQuery;
import org.apollo.oauth.administration.api.organization.OrganizationScopeResult;
import org.apollo.oauth.administration.api.organization.OrganizationScopeSaveCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo组织作用域管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboOrganizationScopeAdministrationOperations implements OrganizationScopeAdministrationOperations {

    @DubboReference
    private OrganizationScopeAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<OrganizationScopeResult> pageOrganizationScopes(OrganizationScopePageQuery query) {
        return delegate.pageOrganizationScopes(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationScopeResult> listOrganizationScopes(OrganizationScopeQuery query) {
        return delegate.listOrganizationScopes(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveOrganizationScope(OrganizationScopeSaveCommand command) {
        return delegate.saveOrganizationScope(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteOrganizationScopeById(Long id) {
        return delegate.deleteOrganizationScopeById(id);
    }
}
