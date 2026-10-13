package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.List;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaPageQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaSaveCommand;
import org.apollo.oauth.administration.api.shared.PageResult;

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
    public Boolean saveEnterpriseCa(EnterpriseCaSaveCommand command) {
        return executor.postForObject(AdministrationPaths.ENTERPRISE_CAS_SAVE, command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteEnterpriseCaById(Long id) {
        return executor.deleteForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISE_CAS_DELETE, "id", id),
                Boolean.class, null);
    }
}
