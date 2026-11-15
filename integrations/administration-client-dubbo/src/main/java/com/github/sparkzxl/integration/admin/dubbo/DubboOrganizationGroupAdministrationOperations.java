package com.github.sparkzxl.integration.admin.dubbo;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationGroupActionResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationGroupAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationGroupPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationGroupQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationGroupResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationGroupSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationGroupUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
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
    public OrganizationGroupActionResult saveOrganizationGroup(OrganizationGroupSaveCommand command) {
        return delegate.saveOrganizationGroup(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationGroupActionResult updateOrganizationGroup(OrganizationGroupUpdateCommand command) {
        return delegate.updateOrganizationGroup(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationGroupActionResult deleteOrganizationGroupById(Long id) {
        return delegate.deleteOrganizationGroupById(id);
    }
}
