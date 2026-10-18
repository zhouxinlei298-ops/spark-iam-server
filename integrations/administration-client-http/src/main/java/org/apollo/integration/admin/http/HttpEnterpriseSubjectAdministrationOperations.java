package org.apollo.integration.admin.http;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseSubjectActionResult;
import java.util.HashMap;
import java.util.Map;
import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseSubjectAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseSubjectResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSubjectSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSubjectUpdateCommand;

/**
 * HTTP企业主体管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpEnterpriseSubjectAdministrationOperations implements EnterpriseSubjectAdministrationOperations {

    private final HttpInvocationExecutor executor;

    /**
     * HttpEnterpriseSubjectAdministrationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpEnterpriseSubjectAdministrationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseSubjectResult getEnterpriseSubjectById(Long id) {
        return executor.getForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISE_SUBJECTS_BY_ID, "id", id),
                EnterpriseSubjectResult.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseSubjectResult getEnterpriseSubjectByCode(String socialCreditCode) {
        Map<String, Object> params = new HashMap<>();
        params.put("socialCreditCode", socialCreditCode);
        return executor.getForObject(AdministrationPaths.ENTERPRISE_SUBJECTS_BY_CODE,
                EnterpriseSubjectResult.class, params);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseSubjectActionResult saveEnterpriseSubject(EnterpriseSubjectSaveCommand command) {
        return EnterpriseSubjectActionResult.of(executor.postForObject(AdministrationPaths.ENTERPRISE_SUBJECTS_SAVE, command, Boolean.class));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseSubjectActionResult updateEnterpriseSubject(EnterpriseSubjectUpdateCommand command) {
        return EnterpriseSubjectActionResult.of(executor.postForObject(
                AdministrationPaths.expand(AdministrationPaths.ENTERPRISE_SUBJECTS_UPDATE, "id", idOf(command)),
                command, Boolean.class));
    }

    private static long idOf(EnterpriseSubjectUpdateCommand command) {
        if (command == null || command.getId() == null) {
            throw new IllegalArgumentException("enterprise subject update requires an id");
        }
        return command.getId();
    }
}
