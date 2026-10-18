package org.apollo.integration.admin.http;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseCaActionResult;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseCaAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseCaPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseCaQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseCaResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseCaSaveCommand;
import org.apollo.integration.admin.api.shared.paging.PageResult;

/**
 * HTTP企业CA管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpEnterpriseCaAdministrationOperations implements EnterpriseCaAdministrationOperations {

    private static final TypeReference<PageResult<EnterpriseCaResult>> PAGE =
            new TypeReference<PageResult<EnterpriseCaResult>>() {
            };
    private static final TypeReference<List<EnterpriseCaResult>> LIST =
            new TypeReference<List<EnterpriseCaResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpEnterpriseCaAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpEnterpriseCaAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseCaResult> pageEnterpriseCas(EnterpriseCaPageQuery query) {
        return executor.postForObject(AdministrationPaths.ENTERPRISE_CAS_PAGE, query, PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseCaResult> listEnterpriseCasBySocialCode(String socialCode) {
        return executor.postForObject(AdministrationPaths.ENTERPRISE_CAS_LIST_BY_SOCIAL, socialCode, LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseCaResult getEnterpriseCaByParam(EnterpriseCaQuery query) {
        return executor.postForObject(AdministrationPaths.ENTERPRISE_CAS_BY_PARAM, query, EnterpriseCaResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseCaActionResult saveEnterpriseCa(EnterpriseCaSaveCommand command) {
        return EnterpriseCaActionResult.of(executor.postForObject(AdministrationPaths.ENTERPRISE_CAS_SAVE, command, Boolean.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseCaActionResult deleteEnterpriseCaById(Long id) {
        return EnterpriseCaActionResult.of(executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISE_CAS_DELETE, "id", id),
                Boolean.class, null));
    }
}
