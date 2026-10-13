package org.apollo.integration.admin.http;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.enterprise.*;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.shared.PageResult;

/**
 * HTTP企业管理Operations。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-07 11:14:00
 */
public class HttpEnterpriseAdministrationOperations implements EnterpriseAdministrationOperations {

    private static final TypeReference<PageResult<EnterpriseResult>> PAGE =
            new TypeReference<PageResult<EnterpriseResult>>() {
            };
    private static final TypeReference<List<EnterpriseResult>> LIST =
            new TypeReference<List<EnterpriseResult>>() {
            };
    private static final TypeReference<List<UserResult>> USER_LIST =
            new TypeReference<List<UserResult>>() {
            };

    private final HttpInvocationExecutor executor;

    /**
     * HttpEnterpriseAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpEnterpriseAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseResult> pageEnterprises(EnterprisePageQuery query) {
        return executor.postForObject(AdministrationPaths.ENTERPRISES_PAGE, query, PAGE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseResult> listEnterprises(EnterpriseQuery query) {
        return executor.postForObject(AdministrationPaths.ENTERPRISES_LIST, query, LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseResult getEnterpriseById(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISES_BY_ID, "id", id),
                EnterpriseResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseResult getEnterpriseByCode(String socialCreditCode) {
        Map<String, Object> params = new HashMap<>();
        params.put("socialCreditCode", socialCreditCode);
        return executor.getForObject(AdministrationPaths.ENTERPRISES_BY_CODE, EnterpriseResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveEnterprise(EnterpriseSaveCommand command) {
        return executor.postForObject(AdministrationPaths.ENTERPRISES_SAVE, command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateEnterprise(EnterpriseUpdateCommand command) {
        return executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISES_UPDATE, "id", idOf(command)),
                command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean registerEnterprise(EnterpriseSaveCommand command) {
        return executor.postForObject(AdministrationPaths.ENTERPRISES_REGISTER, command, Boolean.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> enterpriseUserList(EnterpriseQuery query) {
        return executor.postForObject(AdministrationPaths.ENTERPRISES_USERS, query, USER_LIST);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseResult registerEnterpriseUser(EnterpriseUserRegisterCommand command) {
        return executor.postForObject(AdministrationPaths.ENTERPRISES_REGISTER_USER, command, EnterpriseResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveEnterpriseAndQualificationBatch(List<EnterpriseAndQualificationSaveCommand> commands) {
        return executor.postForObject(AdministrationPaths.ENTERPRISES_QUALIFICATION_BATCH, commands, Boolean.class);
    }

    private static long idOf(EnterpriseUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("enterprise update requires an id");
        }
        return command.getId();
    }
}
