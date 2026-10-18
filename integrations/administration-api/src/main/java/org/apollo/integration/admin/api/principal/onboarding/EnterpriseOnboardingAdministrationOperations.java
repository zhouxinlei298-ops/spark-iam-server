package org.apollo.integration.admin.api.principal.onboarding;

import org.apollo.integration.admin.api.principal.onboarding.command.OnboardEnterpriseCommand;
import org.apollo.integration.admin.api.principal.enterprise.ref.EnterpriseRef;

/** 企业初始化与用户关联能力；不属于普通企业 CRUD。 */
public interface EnterpriseOnboardingAdministrationOperations {
    /** 在原服务事务中初始化企业并关联已有用户。 */
    EnterpriseRef onboardEnterprise(OnboardEnterpriseCommand command);
}
