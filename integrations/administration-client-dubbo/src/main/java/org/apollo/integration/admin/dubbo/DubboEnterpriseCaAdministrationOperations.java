package org.apollo.integration.admin.dubbo;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseCaActionResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseCaAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseCaPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseCaQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseCaResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseCaSaveCommand;
import org.apollo.integration.admin.api.shared.paging.PageResult;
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
    public EnterpriseCaActionResult saveEnterpriseCa(EnterpriseCaSaveCommand command) {
        return delegate.saveEnterpriseCa(command);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseCaActionResult deleteEnterpriseCaById(Long id) {
        return delegate.deleteEnterpriseCaById(id);
    }
}
