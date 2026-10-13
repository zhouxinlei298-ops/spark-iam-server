package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAuthAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAuthPageQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAuthResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAuthSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAuthUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * HTTP企业认证管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpEnterpriseAuthAdministrationOperations implements EnterpriseAuthAdministrationOperations {

    private static final TypeReference<PageResult<EnterpriseAuthResult>> PAGE =
            new TypeReference<PageResult<EnterpriseAuthResult>>() {
            };
    private static final TypeReference<List<EnterpriseAuthResult>> LIST =
            new TypeReference<List<EnterpriseAuthResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpEnterpriseAuthAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpEnterpriseAuthAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseAuthResult> pageEnterpriseAuths(EnterpriseAuthPageQuery query) {
        return executor.postForObject(AdministrationPaths.ENTERPRISE_AUTHS_PAGE, query, PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthResult getEnterpriseAuthById(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISE_AUTHS_BY_ID, "id", id),
                EnterpriseAuthResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthResult getEnterpriseAuthBySocialCode(String socialCode) {
        Map<String, Object> params = new HashMap<>();
        params.put("socialCode", socialCode);
        return executor.getForObject(AdministrationPaths.ENTERPRISE_AUTHS_BY_SOCIAL, EnterpriseAuthResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseAuthResult> getEnterpriseAuthListBySocialCode(String socialCode) {
        Map<String, Object> params = new HashMap<>();
        params.put("socialCode", socialCode);
        return executor.getForObject(AdministrationPaths.ENTERPRISE_AUTHS_LIST_BY_SOCIAL, LIST, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthResult getEnterpriseAuthByUserId(Long userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", userId);
        return executor.getForObject(AdministrationPaths.ENTERPRISE_AUTHS_BY_USER, EnterpriseAuthResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseAuthResult> getEnterpriseAuthListByUserId(Long userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", userId);
        return executor.getForObject(AdministrationPaths.ENTERPRISE_AUTHS_LIST_BY_USER, LIST, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveEnterpriseAuth(EnterpriseAuthSaveCommand command) {
        return executor.postForObject(AdministrationPaths.ENTERPRISE_AUTHS_SAVE, command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateEnterpriseAuth(EnterpriseAuthUpdateCommand command) {
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISE_AUTHS_UPDATE, "id", idOf(command)),
                command, Boolean.class);
    }

    private static long idOf(EnterpriseAuthUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("enterprise auth update requires an id");
        }
        return command.getId();
    }
}
