package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.organization.OrganizationGroupAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationGroupPageQuery;
import org.apollo.oauth.administration.api.organization.OrganizationGroupQuery;
import org.apollo.oauth.administration.api.organization.OrganizationGroupResult;
import org.apollo.oauth.administration.api.organization.OrganizationGroupSaveCommand;
import org.apollo.oauth.administration.api.organization.OrganizationGroupUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo组织组管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboOrganizationGroupAdministrationOperations implements OrganizationGroupAdministrationOperations {

    @DubboReference
    private OrganizationGroupAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<OrganizationGroupResult> pageOrganizationGroups(OrganizationGroupPageQuery query) {
        return delegate.pageOrganizationGroups(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationGroupResult> listOrganizationGroups(OrganizationGroupQuery query) {
        return delegate.listOrganizationGroups(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationGroupResult getOrganizationGroupById(Long id) {
        return delegate.getOrganizationGroupById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveOrganizationGroup(OrganizationGroupSaveCommand command) {
        return delegate.saveOrganizationGroup(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateOrganizationGroup(OrganizationGroupUpdateCommand command) {
        return delegate.updateOrganizationGroup(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteOrganizationGroupById(Long id) {
        return delegate.deleteOrganizationGroupById(id);
    }
}
