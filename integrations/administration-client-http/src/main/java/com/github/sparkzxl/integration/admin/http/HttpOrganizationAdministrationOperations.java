package com.github.sparkzxl.integration.admin.http;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationActionResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationCountResult;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import com.github.sparkzxl.integration.admin.http.internal.AdministrationPaths;
import com.github.sparkzxl.integration.admin.http.internal.HttpInvocationExecutor;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;

/**
 * HTTP组织管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpOrganizationAdministrationOperations implements OrganizationAdministrationOperations {

    private static final TypeReference<PageResult<OrganizationResult>> ORG_PAGE =
            new TypeReference<PageResult<OrganizationResult>>() {
            };
    private static final TypeReference<List<OrganizationResult>> ORG_LIST =
            new TypeReference<List<OrganizationResult>>() {
            };
    private static final TypeReference<List<UserResult>> USER_LIST =
            new TypeReference<List<UserResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpOrganizationAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpOrganizationAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<OrganizationResult> pageOrganizations(OrganizationPageQuery query) {
        return executor.postForObject(AdministrationPaths.ORGANIZATIONS_PAGE, query, ORG_PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationResult> listOrganizations(OrganizationQuery query) {
        return executor.postForObject(AdministrationPaths.ORGANIZATIONS_LIST, query, ORG_LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationResult> recursiveListOrganizations(OrganizationQuery query) {
        return executor.postForObject(AdministrationPaths.ORGANIZATIONS_LIST_RECURSIVE, query, ORG_LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationCountResult countOrganizations(OrganizationQuery query) {
        return OrganizationCountResult.of(executor.postForObject(AdministrationPaths.ORGANIZATIONS_COUNT, query, Long.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationResult getOrganizationById(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.ORGANIZATIONS_BY_ID, "id", id),
                OrganizationResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationResult getOrganizationByParam(OrganizationQuery query) {
        return executor.postForObject(AdministrationPaths.ORGANIZATIONS_BY_PARAM, query, OrganizationResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findAllParentIds(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.ORGANIZATIONS_PARENT_IDS, "id", id),
                new TypeReference<List<Long>>() {
                });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationWriteResult saveOrganization(OrganizationSaveCommand command) {
        return OrganizationWriteResult.of(executor.postForObject(AdministrationPaths.ORGANIZATIONS_SAVE, command, Long.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationWriteResult updateOrganization(OrganizationUpdateCommand command) {
        return OrganizationWriteResult.of(executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.ORGANIZATIONS_UPDATE, "id", idOf(command)),
                command, Long.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationActionResult deleteOrganizationById(Long id) {
        return OrganizationActionResult.of(executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.ORGANIZATIONS_DELETE, "id", id),
                Boolean.class, null));
    }

    private static long idOf(OrganizationUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("organization update requires an id");
        }
        return command.getId();
    }
}
