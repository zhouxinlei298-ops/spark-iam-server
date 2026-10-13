package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.organization.OrganizationAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationPageQuery;
import org.apollo.oauth.administration.api.organization.OrganizationQuery;
import org.apollo.oauth.administration.api.organization.OrganizationResult;
import org.apollo.oauth.administration.api.organization.OrganizationSaveCommand;
import org.apollo.oauth.administration.api.organization.OrganizationUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;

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
    public Long countOrganizations(OrganizationQuery query) {
        return executor.postForObject(AdministrationPaths.ORGANIZATIONS_COUNT, query, Long.class);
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
    public Long saveOrganization(OrganizationSaveCommand command) {
        return executor.postForObject(AdministrationPaths.ORGANIZATIONS_SAVE, command, Long.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateOrganization(OrganizationUpdateCommand command) {
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.ORGANIZATIONS_UPDATE, "id", idOf(command)),
                command, Long.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteOrganizationById(Long id) {
        return executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.ORGANIZATIONS_DELETE, "id", id),
                Boolean.class, null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> organizationUserList(OrganizationQuery query) {
        return executor.postForObject(AdministrationPaths.ORGANIZATIONS_USERS, query, USER_LIST);
    }

    private static long idOf(OrganizationUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("organization update requires an id");
        }
        return command.getId();
    }
}
