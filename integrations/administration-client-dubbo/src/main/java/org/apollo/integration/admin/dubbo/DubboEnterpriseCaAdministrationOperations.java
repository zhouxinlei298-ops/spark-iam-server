package org.apollo.integration.admin.dubbo;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaPageQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaSaveCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo企业CA管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
@RequiredArgsConstructor
public class DubboEnterpriseCaAdministrationOperations implements EnterpriseCaAdministrationOperations {

    @DubboReference
    private EnterpriseCaAdministrationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseCaResult> pageEnterpriseCas(EnterpriseCaPageQuery query) {
        return delegate.pageEnterpriseCas(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseCaResult> listEnterpriseCasBySocialCode(String socialCode) {
        return delegate.listEnterpriseCasBySocialCode(socialCode);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseCaResult getEnterpriseCaByParam(EnterpriseCaQuery query) {
        return delegate.getEnterpriseCaByParam(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveEnterpriseCa(EnterpriseCaSaveCommand command) {
        return delegate.saveEnterpriseCa(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteEnterpriseCaById(Long id) {
        return delegate.deleteEnterpriseCaById(id);
    }
}
