package org.apollo.integration.admin.http;

import org.apollo.integration.admin.api.principal.onboarding.EnterpriseOnboardingAdministrationOperations;
import org.apollo.integration.admin.api.principal.onboarding.command.OnboardEnterpriseCommand;
import org.apollo.integration.admin.api.principal.enterprise.ref.EnterpriseRef;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.integration.admin.http.internal.AdministrationPaths;

/**
 * 独立企业初始化客户端；保留原注册关联路径。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
public class HttpEnterpriseOnboardingAdministrationOperations implements EnterpriseOnboardingAdministrationOperations {
    private final HttpInvocationExecutor executor;
    public HttpEnterpriseOnboardingAdministrationOperations(HttpInvocationExecutor executor) { this.executor = executor; }

    @Override
    public EnterpriseRef onboardEnterprise(OnboardEnterpriseCommand command) {
        return executor.postForObject(AdministrationPaths.ENTERPRISES_REGISTER_USER, command, EnterpriseRef.class);
    }
}
