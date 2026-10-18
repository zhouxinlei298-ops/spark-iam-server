package org.apollo.integration.admin.dubbo;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseActionResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAndQualificationSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterprisePageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseUpdateCommand;
import org.apollo.integration.admin.api.principal.user.ref.UserRef;
import org.apollo.integration.admin.api.shared.paging.PageResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo企业管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboEnterpriseAdministrationOperations implements EnterpriseAdministrationOperations {

    @DubboReference
    private EnterpriseAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseResult> pageEnterprises(EnterprisePageQuery query) {
        return delegate.pageEnterprises(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseResult> listEnterprises(EnterpriseQuery query) {
        return delegate.listEnterprises(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseResult getEnterpriseById(Long id) {
        return delegate.getEnterpriseById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseResult getEnterpriseByCode(String socialCreditCode) {
        return delegate.getEnterpriseByCode(socialCreditCode);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseActionResult saveEnterprise(EnterpriseSaveCommand command) {
        return delegate.saveEnterprise(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseActionResult updateEnterprise(EnterpriseUpdateCommand command) {
        return delegate.updateEnterprise(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseActionResult registerEnterprise(EnterpriseSaveCommand command) {
        return delegate.registerEnterprise(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserRef> enterpriseUserList(EnterpriseQuery query) {
        return delegate.enterpriseUserList(query);
    }



    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseActionResult saveEnterpriseAndQualificationBatch(List<EnterpriseAndQualificationSaveCommand> commands) {
        return delegate.saveEnterpriseAndQualificationBatch(commands);
    }
}
