package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAndQualificationSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterprisePageQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseUpdateCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseUserRegisterCommand;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.shared.PageResult;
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
    public Boolean saveEnterprise(EnterpriseSaveCommand command) {
        return delegate.saveEnterprise(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateEnterprise(EnterpriseUpdateCommand command) {
        return delegate.updateEnterprise(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean registerEnterprise(EnterpriseSaveCommand command) {
        return delegate.registerEnterprise(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> enterpriseUserList(EnterpriseQuery query) {
        return delegate.enterpriseUserList(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseResult registerEnterpriseUser(EnterpriseUserRegisterCommand command) {
        return delegate.registerEnterpriseUser(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveEnterpriseAndQualificationBatch(List<EnterpriseAndQualificationSaveCommand> commands) {
        return delegate.saveEnterpriseAndQualificationBatch(commands);
    }
}
