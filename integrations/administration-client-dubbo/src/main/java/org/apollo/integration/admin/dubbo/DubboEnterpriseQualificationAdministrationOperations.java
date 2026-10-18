package org.apollo.integration.admin.dubbo;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseQualificationActionResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseQualificationAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQualificationPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQualificationQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseQualificationResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseQualificationSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseQualificationUpdateCommand;
import org.apollo.integration.admin.api.shared.paging.PageResult;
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
    public EnterpriseQualificationActionResult saveEnterpriseQualification(EnterpriseQualificationSaveCommand command) {
        return delegate.saveEnterpriseQualification(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseQualificationActionResult updateEnterpriseQualification(EnterpriseQualificationUpdateCommand command) {
        return delegate.updateEnterpriseQualification(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseQualificationActionResult deleteEnterpriseQualificationById(Long id) {
        return delegate.deleteEnterpriseQualificationById(id);
    }
}
