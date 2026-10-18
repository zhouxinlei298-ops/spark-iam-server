package org.apollo.integration.admin.http;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseActionResult;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAndQualificationSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseUpdateCommand;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterprisePageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseResult;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;

import org.apollo.integration.admin.api.principal.user.ref.UserRef;
import org.apollo.integration.admin.api.shared.paging.PageResult;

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
    private static final TypeReference<List<UserRef>> USER_LIST =
            new TypeReference<List<UserRef>>() {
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
    public EnterpriseActionResult saveEnterprise(EnterpriseSaveCommand command) {
        return EnterpriseActionResult.of(executor.postForObject(AdministrationPaths.ENTERPRISES_SAVE, command, Boolean.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseActionResult updateEnterprise(EnterpriseUpdateCommand command) {
        return EnterpriseActionResult.of(executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISES_UPDATE, "id", idOf(command)),
                command, Boolean.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseActionResult registerEnterprise(EnterpriseSaveCommand command) {
        return EnterpriseActionResult.of(executor.postForObject(AdministrationPaths.ENTERPRISES_REGISTER, command, Boolean.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserRef> enterpriseUserList(EnterpriseQuery query) {
        return executor.postForObject(AdministrationPaths.ENTERPRISES_USERS, query, USER_LIST);
    }



    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseActionResult saveEnterpriseAndQualificationBatch(List<EnterpriseAndQualificationSaveCommand> commands) {
        return EnterpriseActionResult.of(executor.postForObject(AdministrationPaths.ENTERPRISES_QUALIFICATION_BATCH, commands, Boolean.class));
    }

    private static long idOf(EnterpriseUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("enterprise update requires an id");
        }
        return command.getId();
    }
}
