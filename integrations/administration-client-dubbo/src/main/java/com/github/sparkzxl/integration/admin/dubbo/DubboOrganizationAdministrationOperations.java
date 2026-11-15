package com.github.sparkzxl.integration.admin.dubbo;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationActionResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationCountResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo组织管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboOrganizationAdministrationOperations implements OrganizationAdministrationOperations {

    @DubboReference
    private OrganizationAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<OrganizationResult> pageOrganizations(OrganizationPageQuery query) {
        return delegate.pageOrganizations(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationResult> listOrganizations(OrganizationQuery query) {
        return delegate.listOrganizations(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationResult> recursiveListOrganizations(OrganizationQuery query) {
        return delegate.recursiveListOrganizations(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationCountResult countOrganizations(OrganizationQuery query) {
        return delegate.countOrganizations(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationResult getOrganizationById(Long id) {
        return delegate.getOrganizationById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationResult getOrganizationByParam(OrganizationQuery query) {
        return delegate.getOrganizationByParam(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findAllParentIds(Long id) {
        return delegate.findAllParentIds(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationWriteResult saveOrganization(OrganizationSaveCommand command) {
        return delegate.saveOrganization(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationWriteResult updateOrganization(OrganizationUpdateCommand command) {
        return delegate.updateOrganization(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationActionResult deleteOrganizationById(Long id) {
        return delegate.deleteOrganizationById(id);
    }

}
