package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.organization.OrganizationGroupAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationGroupPageQuery;
import org.apollo.oauth.administration.api.organization.OrganizationGroupQuery;
import org.apollo.oauth.administration.api.organization.OrganizationGroupResult;
import org.apollo.oauth.administration.api.organization.OrganizationGroupSaveCommand;
import org.apollo.oauth.administration.api.organization.OrganizationGroupUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * HTTP组织组管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpOrganizationGroupAdministrationOperations implements OrganizationGroupAdministrationOperations {

    private static final TypeReference<PageResult<OrganizationGroupResult>> PAGE =
            new TypeReference<PageResult<OrganizationGroupResult>>() {
            };
    private static final TypeReference<List<OrganizationGroupResult>> LIST =
            new TypeReference<List<OrganizationGroupResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpOrganizationGroupAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpOrganizationGroupAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<OrganizationGroupResult> pageOrganizationGroups(OrganizationGroupPageQuery query) {
        return executor.postForObject(AdministrationPaths.ORG_GROUPS_PAGE, query, PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationGroupResult> listOrganizationGroups(OrganizationGroupQuery query) {
        return executor.postForObject(AdministrationPaths.ORG_GROUPS_LIST, query, LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationGroupResult getOrganizationGroupById(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.ORG_GROUPS_BY_ID, "id", id),
                OrganizationGroupResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveOrganizationGroup(OrganizationGroupSaveCommand command) {
        return executor.postForObject(AdministrationPaths.ORG_GROUPS_SAVE, command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateOrganizationGroup(OrganizationGroupUpdateCommand command) {
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.ORG_GROUPS_UPDATE, "id", idOf(command)),
                command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteOrganizationGroupById(Long id) {
        return executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.ORG_GROUPS_DELETE, "id", id),
                Boolean.class, null);
    }

    private static long idOf(OrganizationGroupUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("organization group update requires an id");
        }
        return command.getId();
    }
}
