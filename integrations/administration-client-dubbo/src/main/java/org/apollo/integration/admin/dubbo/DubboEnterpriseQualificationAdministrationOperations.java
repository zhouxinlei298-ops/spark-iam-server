package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationPageQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo企业资质管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboEnterpriseQualificationAdministrationOperations implements EnterpriseQualificationAdministrationOperations {

    @DubboReference
    private EnterpriseQualificationAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseQualificationResult> pageEnterpriseQualifications(EnterpriseQualificationPageQuery query) {
        return delegate.pageEnterpriseQualifications(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseQualificationResult> listEnterpriseQualifications(EnterpriseQualificationQuery query) {
        return delegate.listEnterpriseQualifications(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseQualificationResult getEnterpriseQualificationById(Long id) {
        return delegate.getEnterpriseQualificationById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveEnterpriseQualification(EnterpriseQualificationSaveCommand command) {
        return delegate.saveEnterpriseQualification(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateEnterpriseQualification(EnterpriseQualificationUpdateCommand command) {
        return delegate.updateEnterpriseQualification(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteEnterpriseQualificationById(Long id) {
        return delegate.deleteEnterpriseQualificationById(id);
    }
}
