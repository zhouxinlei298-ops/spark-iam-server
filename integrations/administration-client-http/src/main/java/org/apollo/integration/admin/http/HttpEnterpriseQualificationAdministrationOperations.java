package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationPageQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * HTTP企业资质管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpEnterpriseQualificationAdministrationOperations
        implements EnterpriseQualificationAdministrationOperations {

    private static final TypeReference<PageResult<EnterpriseQualificationResult>> PAGE =
            new TypeReference<PageResult<EnterpriseQualificationResult>>() {
            };
    private static final TypeReference<List<EnterpriseQualificationResult>> LIST =
            new TypeReference<List<EnterpriseQualificationResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpEnterpriseQualificationAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpEnterpriseQualificationAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseQualificationResult> pageEnterpriseQualifications(EnterpriseQualificationPageQuery query) {
        return executor.postForObject(AdministrationPaths.ENTERPRISE_QUALS_PAGE, query, PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseQualificationResult> listEnterpriseQualifications(EnterpriseQualificationQuery query) {
        return executor.postForObject(AdministrationPaths.ENTERPRISE_QUALS_LIST, query, LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseQualificationResult getEnterpriseQualificationById(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISE_QUALS_BY_ID, "id", id),
                EnterpriseQualificationResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveEnterpriseQualification(EnterpriseQualificationSaveCommand command) {
        return executor.postForObject(AdministrationPaths.ENTERPRISE_QUALS_SAVE, command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateEnterpriseQualification(EnterpriseQualificationUpdateCommand command) {
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISE_QUALS_UPDATE, "id", idOf(command)),
                command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteEnterpriseQualificationById(Long id) {
        return executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISE_QUALS_DELETE, "id", id),
                Boolean.class, null);
    }

    private static long idOf(EnterpriseQualificationUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("enterprise qualification update requires an id");
        }
        return command.getId();
    }
}
