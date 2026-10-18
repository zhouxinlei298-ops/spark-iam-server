package org.apollo.integration.admin.dubbo;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseSubjectActionResult;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseSubjectAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseSubjectResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSubjectSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSubjectUpdateCommand;
import org.springframework.stereotype.Component;

/**
 * Dubbo企业主体管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboEnterpriseSubjectAdministrationOperations implements EnterpriseSubjectAdministrationOperations {

    @DubboReference
    private EnterpriseSubjectAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseSubjectResult getEnterpriseSubjectById(Long id) {
        return delegate.getEnterpriseSubjectById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseSubjectResult getEnterpriseSubjectByCode(String socialCreditCode) {
        return delegate.getEnterpriseSubjectByCode(socialCreditCode);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseSubjectActionResult saveEnterpriseSubject(EnterpriseSubjectSaveCommand command) {
        return delegate.saveEnterpriseSubject(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseSubjectActionResult updateEnterpriseSubject(EnterpriseSubjectUpdateCommand command) {
        return delegate.updateEnterpriseSubject(command);
    }
}
