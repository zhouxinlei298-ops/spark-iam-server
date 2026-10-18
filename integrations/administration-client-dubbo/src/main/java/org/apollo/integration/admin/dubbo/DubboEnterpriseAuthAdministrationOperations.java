package org.apollo.integration.admin.dubbo;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseAuthActionResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAuthAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseAuthPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseAuthResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAuthSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAuthUpdateCommand;
import org.apollo.integration.admin.api.shared.paging.PageResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo企业认证管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboEnterpriseAuthAdministrationOperations implements EnterpriseAuthAdministrationOperations {

    @DubboReference
    private EnterpriseAuthAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseAuthResult> pageEnterpriseAuths(EnterpriseAuthPageQuery query) {
        return delegate.pageEnterpriseAuths(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthResult getEnterpriseAuthById(Long id) {
        return delegate.getEnterpriseAuthById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthResult getEnterpriseAuthBySocialCode(String socialCode) {
        return delegate.getEnterpriseAuthBySocialCode(socialCode);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseAuthResult> getEnterpriseAuthListBySocialCode(String socialCode) {
        return delegate.getEnterpriseAuthListBySocialCode(socialCode);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthResult getEnterpriseAuthByUserId(Long userId) {
        return delegate.getEnterpriseAuthByUserId(userId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseAuthResult> getEnterpriseAuthListByUserId(Long userId) {
        return delegate.getEnterpriseAuthListByUserId(userId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthActionResult saveEnterpriseAuth(EnterpriseAuthSaveCommand command) {
        return delegate.saveEnterpriseAuth(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthActionResult updateEnterpriseAuth(EnterpriseAuthUpdateCommand command) {
        return delegate.updateEnterpriseAuth(command);
    }
}
