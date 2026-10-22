package org.apollo.integration.admin.dubbo;

import org.apollo.integration.admin.api.principal.onboarding.EnterpriseOnboardingAdministrationOperations;
import org.apollo.integration.admin.api.principal.onboarding.command.OnboardEnterpriseCommand;
import org.apollo.integration.admin.api.principal.enterprise.ref.EnterpriseRef;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

/**
 * 独立企业初始化客户端；保留原注册关联路径。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
public class DubboEnterpriseOnboardingAdministrationOperations implements EnterpriseOnboardingAdministrationOperations {
    @DubboReference
    private EnterpriseOnboardingAdministrationOperations delegate;

    @Override
    public EnterpriseRef onboardEnterprise(OnboardEnterpriseCommand command) {
        return delegate.onboardEnterprise(command);
    }
}
